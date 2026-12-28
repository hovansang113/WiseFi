package com.wisefi.api.grading.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.attempt.repository.AttemptResultRepository;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.dto.AutomaticResult.Breakdown;
import com.wisefi.api.grading.dto.AutomaticResult.FeedbackNote;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient.AnswerSample;
import com.wisefi.api.grading.pii.GradingSubmissionInput;
import com.wisefi.api.grading.pii.PiiAnonymizerService;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class FeedbackWorkService {
	private final AttemptResultRepository results;
	private final AttemptRepository attempts;
	private final AssignmentRepository assignments;
	private final ExamVersionRepository versions;
	private final WritingDraftRepository drafts;
	private final UserRepository users;
	private final PiiAnonymizerService anonymizer;
	private final AutomaticResultView view;
	private final ObjectMapper mapper;

	public FeedbackWorkService(AttemptResultRepository results, AttemptRepository attempts,
			AssignmentRepository assignments, ExamVersionRepository versions, WritingDraftRepository drafts,
			UserRepository users, PiiAnonymizerService anonymizer, AutomaticResultView view, ObjectMapper mapper) {
		this.results = results;
		this.attempts = attempts;
		this.assignments = assignments;
		this.versions = versions;
		this.drafts = drafts;
		this.users = users;
		this.anonymizer = anonymizer;
		this.view = view;
		this.mapper = mapper;
	}

	@Transactional(readOnly = true)
	public FeedbackInput load(long attemptId) {
		var result = results.findById(attemptId).filter(row -> "queued".equals(row.getAnalysisStatus())).orElse(null);
		if (result == null) {
			return null;
		}
		var automatic = view.read(result);
		if (automatic == null) {
			return null;
		}
		if (automatic.details().reviewCount() == 0 && automatic.incorrectCount() == 0) {
			return new FeedbackInput(automatic.details().topics(), List.of());
		}

		var attempt = attempts.findById(attemptId).orElseThrow();
		var assignment = assignments.findById(attempt.getAssignmentId()).orElseThrow();
		var version = versions.findById(assignment.getExamVersionId()).orElseThrow();
		var student = users.findById(attempt.getStudentId()).orElseThrow();
		JsonNode questions = mapper.readTree(version.getQuestions());
		JsonNode answers = mapper.readTree(attempt.getAnswers());
		JsonNode key = mapper.readTree(version.getAnswerKey());
		var samples = new ArrayList<AnswerSample>();
		var sampledTopics = new HashSet<String>();
		for (JsonNode question : questions) {
			String questionId = question.path("id").asString();
			String answer = answers.path(questionId).asString("");
			String topic = question.path("topic").asString();
			String prompt = question.path("prompt").asString();
			if ("ESSAY".equals(question.path("type").asString()) && !answer.isBlank()) {
				samples.add(new AnswerSample(topic, prompt, answer, null));
			} else if ("incorrect".equals(automatic.details().items().get(questionId).status())
					&& sampledTopics.size() < 8 && sampledTopics.add(topic)) {
				var options = question.path("options");
				String expected = key.path(questionId).asString();
				samples.add(new AnswerSample(topic, prompt, options.path(answer).asString(answer),
						options.path(expected).asString(expected)));
			}
		}
		if (questions.isEmpty()) {
			drafts.findByStudentIdAndAssignmentId(attempt.getStudentId(), attempt.getAssignmentId())
					.filter(draft -> !draft.getContent().isBlank())
					.ifPresent(draft -> samples.add(new AnswerSample("Viết", version.getInstructions(), draft.getContent(), null)));
		}
		if (samples.isEmpty()) {
			return new FeedbackInput(automatic.details().topics(), List.of());
		}

		var text = new LinkedHashMap<String, String>();
		for (int index = 0; index < samples.size(); index++) {
			text.put("prompt" + index, samples.get(index).prompt());
			text.put("answer" + index, samples.get(index).answer());
			if (samples.get(index).expectedAnswer() != null) {
				text.put("expected" + index, samples.get(index).expectedAnswer());
			}
		}
		var sanitized = anonymizer.sanitizeForFeedback(new GradingSubmissionInput(attemptId, assignment.getId(),
				student.getId(), student.getFullName(), student.getEmail(), assignment.getRubric(), text));
		var safeSamples = new ArrayList<AnswerSample>();
		for (int index = 0; index < samples.size(); index++) {
			safeSamples.add(new AnswerSample(samples.get(index).topic(), sanitized.get("prompt" + index),
					sanitized.get("answer" + index), sanitized.get("expected" + index)));
		}
		return new FeedbackInput(automatic.details().topics(), safeSamples);
	}

	@Transactional
	public void complete(long attemptId, List<FeedbackNote> notes) {
		results.lockQueuedAnalysis(attemptId).ifPresent(row -> {
			if (notes.isEmpty()) {
				row.failAnalysis();
			} else {
				row.completeAnalysis(mapper.writeValueAsString(notes), Instant.now());
			}
		});
	}

	public record FeedbackInput(List<Breakdown> topics, List<AnswerSample> samples) {
	}
}
