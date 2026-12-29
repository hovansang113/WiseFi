package com.wisefi.api.grading.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.wisefi.api.attempt.repository.AttemptResultRepository;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient.FeedbackAnalysis;
import com.wisefi.api.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GradingWorker {
	private static final Logger LOG = LoggerFactory.getLogger(GradingWorker.class);
	private final AttemptResultRepository results;
	private final AutomaticGradingService grades;
	private final FeedbackWorkService feedback;
	private final GroqFeedbackClient client;
	private final NotificationService notifications;
	private final Map<Long, Retry> retries = new HashMap<>();

	public GradingWorker(AttemptResultRepository results, AutomaticGradingService grades,
			FeedbackWorkService feedback, GroqFeedbackClient client) {
		this(results, grades, feedback, client, null);
	}

	@Autowired
	public GradingWorker(AttemptResultRepository results, AutomaticGradingService grades,
			FeedbackWorkService feedback, GroqFeedbackClient client, NotificationService notifications) {
		this.results = results;
		this.grades = grades;
		this.feedback = feedback;
		this.client = client;
		this.notifications = notifications;
	}

	@Scheduled(initialDelayString = "${wisefi.grading.poll-ms:5000}", fixedDelayString = "${wisefi.grading.poll-ms:5000}")
	public void processPending() {
		for (long attemptId : results.findUnscoredAttempts(PageRequest.of(0, 20))) {
			try {
				grades.gradeExistingAttempt(attemptId);
			} catch (RuntimeException failure) {
				LOG.warn("Could not backfill grade for attempt {} ({})", attemptId, failure.getClass().getSimpleName());
				grades.failExistingGrade(attemptId);
			}
		}
		if (!client.isEnabled()) {
			return;
		}
		Instant now = Instant.now();
		List<Long> completedBatchIds = new ArrayList<>();
		for (long attemptId : results.findQueuedAnalysis(PageRequest.of(0, 20)).stream()
				.filter(id -> !retries.containsKey(id) || !retries.get(id).after().isAfter(now))
				.limit(3).toList()) {
			try {
				var input = feedback.load(attemptId);
				if (input != null) {
					feedback.complete(attemptId, client.analyzeForReview(input.topics(), input.samples(), input.writingCriteria()),
							input.draftScore());
					if (input.draftScore() != null) {
						completedBatchIds.add(attemptId);
					}
				}
				retries.remove(attemptId);
			} catch (RuntimeException failure) {
				LOG.warn("Could not generate feedback for attempt {} ({})", attemptId, failure.getClass().getSimpleName());
				int failures = retries.containsKey(attemptId) ? retries.get(attemptId).failures() + 1 : 1;
				if (isTemporary(failure) && failures < 3) {
					retries.put(attemptId, new Retry(failures, Instant.now().plusSeconds(15L * failures)));
				} else {
					retries.remove(attemptId);
					feedback.complete(attemptId, new FeedbackAnalysis(List.of(), Map.of()), null);
				}
			}
		}
		if (!completedBatchIds.isEmpty() && notifications != null) {
			notifications.notifyAiGradingReadyForCompletedAttempts(completedBatchIds);
		}
	}

	private static boolean isTemporary(RuntimeException failure) {
		if (failure instanceof RestClientResponseException response) {
			return response.getStatusCode().value() == 429 || response.getStatusCode().is5xxServerError();
		}
		return failure instanceof ResourceAccessException;
	}

	private record Retry(int failures, Instant after) {
	}
}
