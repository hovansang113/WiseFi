package com.wisefi.api.grading.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.attempt.repository.AttemptResultRepository;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.dto.AutomaticResult.Breakdown;
import com.wisefi.api.grading.dto.AutomaticResult.ItemResult;
import com.wisefi.api.grading.dto.AutomaticResult.ScoreDetails;
import com.wisefi.api.notification.service.NotificationService;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class AutomaticGradingService {
	private static final String CORRECT = "correct";
	private static final String INCORRECT = "incorrect";
	private static final String BLANK = "blank";
	private static final String REVIEW = "review";

	private final AttemptRepository attempts;
	private final AttemptResultRepository results;
	private final AssignmentRepository assignments;
	private final ExamVersionRepository versions;
	private final WritingDraftRepository drafts;
	private final ObjectMapper mapper;
	private final NotificationService notifications;

	public AutomaticGradingService(AttemptRepository attempts, AttemptResultRepository results,
			AssignmentRepository assignments, ExamVersionRepository versions, WritingDraftRepository drafts,
			ObjectMapper mapper) {
		this(attempts, results, assignments, versions, drafts, mapper, null);
	}

	@Autowired
	public AutomaticGradingService(AttemptRepository attempts, AttemptResultRepository results,
			AssignmentRepository assignments, ExamVersionRepository versions, WritingDraftRepository drafts,
			ObjectMapper mapper, NotificationService notifications) {
		this.attempts = attempts;
		this.results = results;
		this.assignments = assignments;
		this.versions = versions;
		this.drafts = drafts;
		this.mapper = mapper;
		this.notifications = notifications;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void gradeFinalizedAttempt(AttemptEntity attempt) {
		if (!attempt.isFinalized() || results.existsById(attempt.getId())) {
			return;
		}
		var assignment = assignments.findById(attempt.getAssignmentId()).orElseThrow();
		var version = versions.findById(assignment.getExamVersionId()).orElseThrow();
		JsonNode questions = mapper.readTree(version.getQuestions());
		JsonNode key = mapper.readTree(version.getAnswerKey());
		JsonNode answers = mapper.readTree(attempt.getAnswers());
		JsonNode layout = version.getExamLayout() == null ? mapper.createObjectNode() : mapper.readTree(version.getExamLayout());

		var items = new LinkedHashMap<String, ItemResult>();
		var sections = new LinkedHashMap<String, Tally>();
		var topics = new LinkedHashMap<String, Tally>();
		var totals = new Tally();
		BigDecimal earned = BigDecimal.ZERO;
		BigDecimal possible = BigDecimal.ZERO;
		BigDecimal examPossible = BigDecimal.ZERO;
		int number = 0;
		for (JsonNode question : questions) {
			number++;
			String id = question.path("id").asString();
			String topic = question.path("topic").asString("Tiếng Anh");
			String section = sectionLabel(layout, number, topic);
			boolean essay = "ESSAY".equals(question.path("type").asString());
			boolean choice = !question.path("options").isEmpty();
			String expected = key.path(id).asString("");
			String submitted = answers.path(id).asString("");
			boolean scorable = !essay && !expected.isBlank();
			String status = submitted.isBlank() ? BLANK : !scorable ? REVIEW
					: matches(submitted, expected, choice) ? CORRECT : INCORRECT;
			BigDecimal points = questionPoints(question);
			examPossible = examPossible.add(points);
			if (scorable) {
				possible = possible.add(points);
				if (CORRECT.equals(status)) {
					earned = earned.add(points);
				}
			}
			items.put(id, new ItemResult(status, topic));
			totals.add(status);
			sections.computeIfAbsent(section, ignored -> new Tally()).add(status);
			topics.computeIfAbsent(topic, ignored -> new Tally()).add(status);
		}

		if (items.isEmpty()) {
			examPossible = BigDecimal.ONE;
			var draft = drafts.findByStudentIdAndAssignmentId(attempt.getStudentId(), attempt.getAssignmentId());
			String status = draft.filter(value -> !value.getContent().isBlank()).isPresent() ? REVIEW : BLANK;
			items.put("writing", new ItemResult(status, "Viết"));
			totals.add(status);
			topics.computeIfAbsent("Viết", ignored -> new Tally()).add(status);
			sections.putAll(topics);
		}

		BigDecimal score = possible.signum() == 0 ? BigDecimal.ZERO
				: earned.multiply(BigDecimal.TEN).divide(possible, 3, RoundingMode.HALF_UP);
		var details = new ScoreDetails(1, totals.review, possible, breakdowns(sections), breakdowns(topics), items);
		boolean hasEvidence = totals.correct + totals.incorrect + totals.review > 0;
		Instant now = Instant.now();
		var result = new AttemptResultEntity(attempt.getId(), score, totals.correct, totals.incorrect, totals.blank,
				mapper.writeValueAsString(details), now, hasEvidence);
		if ("exam".equals(assignment.getMode())) {
			result.prepareForReview(totals.review == 0 ? scoreOutOfTen(earned, examPossible) : null);
		} else {
			result.release(now);
		}
		results.save(result);
		if ("exam".equals(assignment.getMode()) && totals.review == 0 && notifications != null) {
			notifications.notifyAiGradingReadyForCompletedAttempts(List.of(attempt.getId()));
		}
	}

	static BigDecimal questionPoints(JsonNode question) {
		return question.path("points").isNumber() ? question.path("points").decimalValue() : BigDecimal.ONE;
	}

	static BigDecimal scoreOutOfTen(BigDecimal earned, BigDecimal possible) {
		return possible.signum() <= 0 ? null : earned.multiply(BigDecimal.TEN).divide(possible, 3, RoundingMode.HALF_UP);
	}

	@Transactional
	public void gradeExistingAttempt(long attemptId) {
		attempts.findByIdWithLock(attemptId).ifPresent(this::gradeFinalizedAttempt);
	}

	@Transactional
	public void failExistingGrade(long attemptId) {
		attempts.findByIdWithLock(attemptId).filter(AttemptEntity::isFinalized).ifPresent(attempt -> {
			if (!results.existsById(attemptId)) {
				results.save(new AttemptResultEntity(attemptId));
			}
		});
	}

	private static boolean matches(String submitted, String expected, boolean choice) {
		return choice ? submitted.strip().equals(expected) : normalize(submitted).equals(normalize(expected));
	}

	private static String normalize(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFC).strip().toLowerCase(Locale.ROOT)
				.replace('’', '\'').replaceAll("\\s+", " ").replaceFirst("[.!?]+$", "").stripTrailing();
	}

	private static String sectionLabel(JsonNode layout, int question, String fallback) {
		for (JsonNode section : layout.path("sections")) {
			if (question >= section.path("firstQuestion").asInt() && question <= section.path("lastQuestion").asInt()) {
				return section.path("part").asString(fallback);
			}
		}
		return fallback;
	}

	private static List<Breakdown> breakdowns(Map<String, Tally> groups) {
		var breakdowns = new ArrayList<Breakdown>();
		groups.forEach((label, tally) ->
				breakdowns.add(new Breakdown(label, tally.correct, tally.incorrect, tally.blank, tally.review)));
		return breakdowns;
	}

	private static final class Tally {
		private int correct;
		private int incorrect;
		private int blank;
		private int review;

		private void add(String status) {
			switch (status) {
				case CORRECT -> correct++;
				case INCORRECT -> incorrect++;
				case BLANK -> blank++;
				case REVIEW -> review++;
			}
		}
	}
}
