package com.wisefi.api.pre_exam.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.wisefi.api.pre_exam.dto.response.PreExamInfoResponse;
import com.wisefi.api.pre_exam.repository.StudentPreExamRepository;
import com.wisefi.api.pre_exam.repository.StudentPreExamRepository.PreExamAssignmentRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class StudentPreExamService {
	private static final Pattern WORD_RANGE_PATTERN = Pattern.compile(
			"(\\d{2,4})\\s*(?:-|–|—|to|đến)\\s*(\\d{2,4})\\s*(?:words?|từ)\\b",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern MIN_WORD_PATTERN = Pattern.compile(
			"(?:at\\s+least|minimum|tối\\s+thiểu)\\s+(\\d{2,4})\\s*(?:words?|từ)\\b",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);
	private static final Pattern SINGLE_WORD_TARGET_PATTERN = Pattern.compile(
			"(?:about|around|approximately|at\\s+least|minimum|maximum|at\\s+most|up\\s+to|khoảng|tối\\s+thiểu|tối\\s+đa|~)?\\s*(\\d{2,4})\\s*(?:words?|từ)\\b",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
	);

	private final StudentPreExamRepository repository;
	private final ObjectMapper mapper;
	private final Clock clock;

	@Autowired
	public StudentPreExamService(StudentPreExamRepository repository, ObjectMapper mapper) {
		this(repository, mapper, Clock.systemUTC());
	}

	StudentPreExamService(StudentPreExamRepository repository, ObjectMapper mapper, Clock clock) {
		this.repository = repository;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Optional<PreExamInfoResponse> getPreExamInfo(long studentId, long assignmentId) {
		return repository.findAssignmentForStudent(studentId, assignmentId)
				.map(this::toPreExamInfo);
	}

	PreExamInfoResponse toPreExamInfo(PreExamAssignmentRow row) {
		Instant now = Instant.now(clock);
		boolean isExam = "exam".equalsIgnoreCase(row.mode());
		boolean lockedBeforeStart = isExam
				&& row.scheduledStartAt() != null
				&& now.isBefore(row.scheduledStartAt());

		String status = resolveStatus(row.attemptStatus(), row.gradingStatus());
		WordRange wordRange = lockedBeforeStart
				? new WordRange(null, null)
				: extractWordRange(row.examLayoutJson(), row.questionsJson());

		return new PreExamInfoResponse(
				row.assignmentId(),
				row.classroomId(),
				extractCode(row.classroomRawName(), row.classroomId()),
				extractDisplayName(row.classroomRawName()),
				row.teacherName(),
				row.title(),
				isExam ? "exam" : "practice",
				status,
				isExam ? row.durationSeconds() : null,
				row.assignedAt(),
				row.scheduledStartAt(),
				row.dueAt(),
				now,
				lockedBeforeStart,
				wordRange.min(),
				wordRange.max(),
				isExam && row.monitorTab(),
				isExam && (row.monitorCamera() || row.recordingRequired()),
				isExam && row.monitorFullscreen(),
				row.attemptId()
		);
	}

	public WordRange extractWordRange(String examLayoutJson, String questionsJson) {
		if (questionsJson != null && !questionsJson.isBlank()) {
			try {
				JsonNode questions = mapper.readTree(questionsJson);
				if (questions.isArray()) {
					for (JsonNode question : questions) {
						String type = question.path("type").asString("");
						if ("ESSAY".equalsIgnoreCase(type)) {
							String prompt = question.path("prompt").asString("");
							WordRange fromPrompt = parseEssayWordLimitsFromPrompt(prompt);
							if (fromPrompt != null) {
								return fromPrompt;
							}
						}
					}
				}
			} catch (JacksonException ignored) {
				// Fall back to layout metadata when question JSON cannot be parsed.
			}
		}

		if (examLayoutJson != null && !examLayoutJson.isBlank()) {
			try {
				JsonNode layout = mapper.readTree(examLayoutJson);
				JsonNode sections = layout.path("sections");
				if (sections.isArray()) {
					for (JsonNode section : sections) {
						JsonNode wordCountNode = section.get("wordCount");
						if (wordCountNode != null && wordCountNode.isNumber() && wordCountNode.intValue() > 0) {
							int target = wordCountNode.intValue();
							return new WordRange(target, target);
						}
					}
				}
			} catch (JacksonException ignored) {
				// Leave word count unspecified when layout metadata is absent or invalid.
			}
		}

		return new WordRange(null, null);
	}

	public static WordRange parseEssayWordLimitsFromPrompt(String prompt) {
		if (prompt == null || prompt.isBlank()) {
			return null;
		}
		Matcher rangeMatcher = WORD_RANGE_PATTERN.matcher(prompt);
		if (rangeMatcher.find()) {
			int first = Integer.parseInt(rangeMatcher.group(1));
			int second = Integer.parseInt(rangeMatcher.group(2));
			return new WordRange(Math.min(first, second), Math.max(first, second));
		}
		Matcher minMatcher = MIN_WORD_PATTERN.matcher(prompt);
		if (minMatcher.find()) {
			int min = Integer.parseInt(minMatcher.group(1));
			return new WordRange(min, null);
		}
		Matcher singleMatcher = SINGLE_WORD_TARGET_PATTERN.matcher(prompt);
		if (singleMatcher.find()) {
			int max = Integer.parseInt(singleMatcher.group(1));
			return new WordRange(null, max);
		}
		return null;
	}

	public static WordRange parseWordRangeFromPrompt(String prompt) {
		if (prompt == null || prompt.isBlank()) {
			return null;
		}
		Matcher rangeMatcher = WORD_RANGE_PATTERN.matcher(prompt);
		if (rangeMatcher.find()) {
			int first = Integer.parseInt(rangeMatcher.group(1));
			int second = Integer.parseInt(rangeMatcher.group(2));
			return new WordRange(Math.min(first, second), Math.max(first, second));
		}
		Matcher singleMatcher = SINGLE_WORD_TARGET_PATTERN.matcher(prompt);
		if (singleMatcher.find()) {
			int count = Integer.parseInt(singleMatcher.group(1));
			return new WordRange(count, count);
		}
		return null;
	}

	private static String resolveStatus(String attemptStatus, String gradingStatus) {
		if ("ready".equals(gradingStatus)) {
			return "results_available";
		}
		if (attemptStatus == null || "awaiting_permission".equals(attemptStatus)) {
			return "not_started";
		}
		if ("in_progress".equals(attemptStatus)) {
			return "in_progress";
		}
		return "submitted";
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

	public record WordRange(Integer min, Integer max) {
	}
}
