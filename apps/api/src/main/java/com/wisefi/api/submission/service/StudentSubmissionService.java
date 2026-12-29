package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.wisefi.api.attempt.repository.AttemptResultRepository;
import com.wisefi.api.attempt.service.AttemptFinalizationService;
import com.wisefi.api.grading.dto.AutomaticResult;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.submission.dto.response.StudentSubmissionStatusResponse;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse.ExamWeaknessSummary;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse.QuestionReference;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse.TopicWeakness;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse.WeakTopicItem;
import com.wisefi.api.submission.repository.StudentSubmissionRepository;
import com.wisefi.api.submission.repository.StudentSubmissionRepository.ReleasedResultRow;
import com.wisefi.api.submission.repository.StudentSubmissionRepository.SubmissionRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class StudentSubmissionService {
	public static final String STATUS_SUCCESSFULLY_SUBMITTED = "Successfully Submitted";
	public static final String STATUS_AUTO_SUBMITTED = "Time's up — Assignment auto-submitted";
	public static final String STATUS_RESULTS_AVAILABLE = "Results Available";
	public static final String MESSAGE_WAITING_FOR_TEACHER = "Waiting for teacher to review results";
	public static final String MESSAGE_RESULTS_PUBLISHED = "Teacher has reviewed and published your results.";

	private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
	private static final TypeReference<List<Map<String, Object>>> LIST_OF_MAPS_TYPE = new TypeReference<>() {};

	private final StudentSubmissionRepository repository;
	private final ObjectMapper mapper;
	private final AttemptFinalizationService finalizationService;
	private final AutomaticResultView automaticResultView;
	private final AttemptResultRepository attemptResultRepository;
	private com.wisefi.api.submission.repository.ReviewWorkspaceRepository workspaces;
	@Autowired
	void setWorkspaces(com.wisefi.api.submission.repository.ReviewWorkspaceRepository workspaces) { this.workspaces = workspaces; }

	public StudentSubmissionService(
			StudentSubmissionRepository repository,
			ObjectMapper mapper,
			AttemptFinalizationService finalizationService,
			AutomaticResultView automaticResultView) {
		this(repository, mapper, finalizationService, automaticResultView, null);
	}

	@Autowired
	public StudentSubmissionService(
			StudentSubmissionRepository repository,
			ObjectMapper mapper,
			AttemptFinalizationService finalizationService,
			AutomaticResultView automaticResultView,
			AttemptResultRepository attemptResultRepository) {
		this.repository = repository;
		this.mapper = mapper;
		this.finalizationService = finalizationService;
		this.automaticResultView = automaticResultView;
		this.attemptResultRepository = attemptResultRepository;
	}

	@Transactional
	public Optional<StudentSubmissionStatusResponse> getSubmissionStatus(long studentId, long assignmentId) {
		finalizationService.finalizeExpiredForStudent(studentId);
		return repository.findSubmissionForStudent(studentId, assignmentId)
				.map(row -> {
					var response = toStatusResponse(row);
					if ("results_available".equals(response.submissionState())
							&& response.attemptId() != null
							&& attemptResultRepository != null) {
						attemptResultRepository.markResultsViewedIfUnset(response.attemptId(), Instant.now());
					}
					return response;
				});
	}

	@Transactional(readOnly = true)
	public StudentWeakTopicsResponse getWeakTopics(long studentId) {
		List<ReleasedResultRow> rows = repository.findReleasedResultsForStudent(studentId);
		Map<String, TopicAccumulator> byTopic = new LinkedHashMap<>();
		List<ExamWeaknessSummary> exams = new java.util.ArrayList<>();

		for (ReleasedResultRow row : rows) {
			var automatic = automaticResultView.read(
					row.score(), row.correctCount(), row.incorrectCount(), row.blankCount(),
					row.gradedAt(), row.itemResultsJson(), row.analysisStatus(), row.topicAnalysisJson());
			if (automatic == null || automatic.details() == null) {
				continue;
			}
			boolean feedbackWasReviewed = row.reviewedAt() == null
					|| (row.analyzedAt() != null && !row.analyzedAt().isAfter(row.reviewedAt()));

			Map<String, List<String>> questionIdsByTopic = new LinkedHashMap<>();
			if (automatic.details().items() != null) {
				automatic.details().items().forEach((questionId, item) -> {
					if (item != null && item.topic() != null && !item.topic().isBlank()
							&& ("incorrect".equals(item.status()) || "review".equals(item.status()))) {
						questionIdsByTopic
								.computeIfAbsent(item.topic().strip(), ignored -> new java.util.ArrayList<>())
								.add(questionId);
					}
				});
			}

			String classroomCode = extractCode(row.classroomRawName(), row.classroomId());
			String classroomName = extractDisplayName(row.classroomRawName());
			Map<String, TopicWeakness> examTopics = new LinkedHashMap<>();
			String firstObservation = null;

			if (automatic.details().topics() != null) {
				for (var topic : automatic.details().topics()) {
					if (topic.label() == null || topic.label().isBlank()) continue;
					String label = topic.label().strip();
					var note = feedbackWasReviewed && automatic.feedback() != null
							? automatic.feedback().stream()
									.filter(item -> label.equalsIgnoreCase(item.topic()))
									.findFirst()
									.orElse(null)
							: null;
					boolean isWeak = topic.incorrect() > 0 || (topic.review() > 0 && note != null);
					if (!isWeak) continue;

					String observation = note != null && note.observation() != null && !note.observation().isBlank()
							? note.observation().strip()
							: "Cần củng cố kiến thức và luyện thêm bài tập ở chủ điểm " + label + ".";
					String recommendation = note != null && note.recommendation() != null && !note.recommendation().isBlank()
							? note.recommendation().strip()
							: null;
					if (firstObservation == null && note != null && note.observation() != null && !note.observation().isBlank()) {
						firstObservation = note.observation().strip();
					}
					examTopics.putIfAbsent(label, new TopicWeakness(label, observation, recommendation));

					TopicAccumulator acc = byTopic.computeIfAbsent(label, ignored -> new TopicAccumulator(label));
					acc.incorrectCount += topic.incorrect();
					acc.reviewCount += topic.review();
					if (note != null) {
						if (acc.explanation == null && note.observation() != null && !note.observation().isBlank()) {
							acc.explanation = note.observation().strip();
						}
						if (acc.recommendation == null && note.recommendation() != null && !note.recommendation().isBlank()) {
							acc.recommendation = note.recommendation().strip();
						}
					}
					List<String> qIds = questionIdsByTopic.getOrDefault(label, List.of());
					acc.references.add(new QuestionReference(
							row.assignmentId(), classroomCode, row.assignmentTitle(), List.copyOf(qIds)));
				}
			}

			if (!examTopics.isEmpty()) {
				String summary = firstObservation != null
						? firstObservation
						: "Cần cải thiện " + examTopics.size() + " chủ điểm: "
								+ String.join(", ", examTopics.keySet().stream().limit(3).toList()) + ".";
				exams.add(new ExamWeaknessSummary(
						row.assignmentId(),
						classroomCode,
						classroomName,
						row.assignmentTitle(),
						List.copyOf(examTopics.values()),
						summary));
			}
		}

		List<WeakTopicItem> items = byTopic.values().stream()
				.sorted((a, b) -> Integer.compare(b.incorrectCount + b.reviewCount, a.incorrectCount + a.reviewCount))
				.map(acc -> new WeakTopicItem(
						acc.topic,
						acc.incorrectCount,
						acc.reviewCount,
						acc.explanation != null
								? acc.explanation
								: "Chủ điểm này có " + acc.incorrectCount + " câu trả lời chưa chính xác trong các bài đã công bố.",
						acc.recommendation,
						List.copyOf(acc.references)))
				.toList();

		return new StudentWeakTopicsResponse(items, List.copyOf(exams));
	}

	private static final class TopicAccumulator {
		final String topic;
		int incorrectCount;
		int reviewCount;
		String explanation;
		String recommendation;
		final List<QuestionReference> references = new java.util.ArrayList<>();

		TopicAccumulator(String topic) {
			this.topic = topic;
		}
	}

	StudentSubmissionStatusResponse toStatusResponse(SubmissionRow row) {
		String attemptStatus = row.attemptStatus();
		boolean isTimedOut = "timed_out".equalsIgnoreCase(attemptStatus);
		boolean isSubmitted = isTimedOut || "submitted".equalsIgnoreCase(attemptStatus);
		boolean exam = "exam".equalsIgnoreCase(row.mode());
		boolean gradeReady = isSubmitted && "ready".equalsIgnoreCase(row.gradingStatus())
				&& (!exam || "sent".equals(row.reviewStatus()));
		var automatic = gradeReady ? automaticResultView.read(row.score(), row.correctCount(), row.incorrectCount(),
				row.blankCount(), row.gradedAt(), row.itemResultsJson(), row.analysisStatus(), row.topicAnalysisJson()) : null;
		boolean teacherApproved = gradeReady && (exam || automatic == null);
		var correctAnswers = gradeReady ? readCorrectAnswers(row) : Map.<String, String>of();

		String classroomCode = extractCode(row.classroomRawName(), row.classroomId());
		String classroomName = extractDisplayName(row.classroomRawName());
		String mode = exam ? "exam" : "practice";

		if (!isSubmitted) {
			return new StudentSubmissionStatusResponse(
					row.assignmentId(),
					row.classroomId(),
					classroomCode,
					classroomName,
					row.teacherName(),
					row.title(),
					mode,
					row.attemptId(),
					"not_submitted",
					"Not Submitted",
					null,
					false,
					false,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					null
			);
		}

		Instant cutoffAt = isTimedOut
				? (row.deadlineAt() != null ? row.deadlineAt() : row.submittedAt())
				: row.deadlineAt();

		if (!teacherApproved) {
			String submissionState = automatic != null ? "results_available" : isTimedOut ? "auto_submitted" : "submitted";
			String headline = isTimedOut ? STATUS_AUTO_SUBMITTED : STATUS_SUCCESSFULLY_SUBMITTED;
			return new StudentSubmissionStatusResponse(
					row.assignmentId(),
					row.classroomId(),
					classroomCode,
					classroomName,
					row.teacherName(),
					row.title(),
					mode,
					row.attemptId(),
					submissionState,
					automatic == null ? headline : STATUS_RESULTS_AVAILABLE,
					automatic == null ? MESSAGE_WAITING_FOR_TEACHER : null,
					isTimedOut,
					false,
					row.submittedAt(),
					cutoffAt,
					null,
					null,
					null,
					null,
					null,
					null,
					null,
					automatic,
					correctAnswers
			);
		}

		// AC4: Teacher approved/published -> transition to "Results Available" and expose published details.
		BigDecimal officialScore = row.teacherScore() != null ? row.teacherScore() : row.score();
		BigDecimal publishedScore = officialScore == null ? null : officialScore.setScale(1, RoundingMode.HALF_UP);
		boolean feedbackWasReviewed = row.reviewedAt() == null
				|| row.analyzedAt() != null && !row.analyzedAt().isAfter(row.reviewedAt());
		var reviewedFeedback = workspaces == null ? null : workspaces.publishedFeedback(row.attemptId());
		var publishedDetails = automatic == null ? null : new AutomaticResult(null, automatic.correctCount(),
				automatic.incorrectCount(), automatic.blankCount(), automatic.gradedAt(), automatic.details(),
				feedbackWasReviewed ? automatic.analysisStatus() : "unavailable",
				reviewedFeedback != null ? reviewedFeedback : feedbackWasReviewed ? automatic.feedback() : List.of());

		return new StudentSubmissionStatusResponse(
				row.assignmentId(),
				row.classroomId(),
				classroomCode,
				classroomName,
				row.teacherName(),
				row.title(),
				mode,
				row.attemptId(),
				"results_available",
				STATUS_RESULTS_AVAILABLE,
				MESSAGE_RESULTS_PUBLISHED,
				isTimedOut,
				true,
				row.submittedAt(),
				cutoffAt,
				row.releasedAt() != null ? row.releasedAt() : row.gradedAt(),
				publishedScore,
				row.correctCount(),
				row.incorrectCount(),
				row.blankCount(),
				automatic == null ? parseJsonMap(row.itemResultsJson()) : null,
				automatic == null ? parseJsonList(row.topicAnalysisJson()) : null,
				publishedDetails,
				correctAnswers
		);
	}

	private Map<String, String> readCorrectAnswers(SubmissionRow row) {
		if (row.answerKeyJson() == null || row.questionsJson() == null) {
			return Map.of();
		}
		try {
			var key = mapper.readTree(row.answerKeyJson());
			var questions = mapper.readTree(row.questionsJson());
			if (!key.isObject() || !questions.isArray()) {
				return Map.of();
			}
			var answers = new LinkedHashMap<String, String>();
			for (var question : questions) {
				String id = question.path("id").asString("");
				var answer = key.path(id);
				if (!id.isBlank() && answer.isString() && !answer.asString().isBlank()
						&& !"ESSAY".equalsIgnoreCase(question.path("type").asString(""))) {
					answers.put(id, answer.asString());
				}
			}
			return answers;
		} catch (JacksonException ignored) {
			return Map.of();
		}
	}

	private Map<String, Object> parseJsonMap(String json) {
		if (json == null || json.isBlank()) return null;
		try {
			return mapper.readValue(json, MAP_TYPE);
		} catch (JacksonException ignored) {
			return null;
		}
	}

	private List<Map<String, Object>> parseJsonList(String json) {
		if (json == null || json.isBlank()) return null;
		try {
			return mapper.readValue(json, LIST_OF_MAPS_TYPE);
		} catch (JacksonException ignored) {
			return null;
		}
	}

	private static String extractCode(String rawName, long id) {
		if (rawName != null) {
			int sep = rawName.indexOf("·");
			if (sep > 0) {
				String prefix = rawName.substring(0, sep).trim();
				if (!prefix.isEmpty() && prefix.length() <= 16) {
					return prefix;
				}
			}
			String trimmed = rawName.trim();
			if (!trimmed.isEmpty() && trimmed.length() <= 12 && !trimmed.contains(" ")) {
				return trimmed.toUpperCase(Locale.ROOT);
			}
		}
		return "CLS-" + id;
	}

	private static String extractDisplayName(String rawName) {
		if (rawName == null || rawName.isBlank()) {
			return "Untitled Class";
		}
		int sep = rawName.indexOf("·");
		if (sep > 0 && sep + 1 < rawName.length()) {
			String rest = rawName.substring(sep + 1).trim();
			if (!rest.isEmpty()) {
				return rest;
			}
		}
		return rawName.trim();
	}
}
