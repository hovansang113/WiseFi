package com.wisefi.api.writing.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.attempt.service.AttemptFinalizationService;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import com.wisefi.api.class_management.repository.ClassroomMemberRepository;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
import com.wisefi.api.exam.entity.ExamVersionEntity;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.pre_exam.service.StudentPreExamService;
import com.wisefi.api.pre_exam.service.StudentPreExamService.WordRange;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.writing.dto.request.PauseAttemptRequest;
import com.wisefi.api.writing.dto.request.SaveWritingDraftRequest;
import com.wisefi.api.writing.dto.request.SubmitAttemptRequest;
import com.wisefi.api.writing.dto.response.WritingAssignmentContext;
import com.wisefi.api.writing.dto.response.WritingAssignmentContext.ExamQuestionItem;
import com.wisefi.api.writing.dto.response.WritingAssignmentContext.ExamSectionItem;
import com.wisefi.api.writing.dto.response.WritingDraftResponse;
import com.wisefi.api.writing.entity.WritingDraftEntity;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class WritingDraftService {
	public enum DraftErrorCode {
		INVALID_ASSIGNMENT,
		STUDENT_NOT_ACTIVE,
		ASSIGNMENT_FORBIDDEN,
		SUBMISSION_FINALIZED,
		VERSION_CONFLICT,
		VALIDATION_FAILED
	}

	public static final class WritingDraftException extends RuntimeException {
		private final DraftErrorCode errorCode;

		public WritingDraftException(DraftErrorCode errorCode, String message) {
			super(message);
			this.errorCode = errorCode;
		}

		public DraftErrorCode errorCode() {
			return errorCode;
		}
	}

	private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {};
	private static final int MAX_WRITTEN_ANSWER_LENGTH = 3000;

	private final UserRepository users;
	private final WritingDraftRepository writingDrafts;
	private final AssignmentRepository assignments;
	private final ClassroomRepository classrooms;
	private final ClassroomMemberRepository classroomMembers;
	private final ExamVersionRepository examVersions;
	private final AttemptRepository attempts;
	private final StudentPreExamService preExamService;
	private final AttemptFinalizationService finalizationService;
	private final ObjectMapper mapper;
	private final java.time.Clock clock;

	@org.springframework.beans.factory.annotation.Autowired
	public WritingDraftService(
			UserRepository users,
			WritingDraftRepository writingDrafts,
			AssignmentRepository assignments,
			ClassroomRepository classrooms,
			ClassroomMemberRepository classroomMembers,
			ExamVersionRepository examVersions,
			AttemptRepository attempts,
			StudentPreExamService preExamService,
			AttemptFinalizationService finalizationService,
			ObjectMapper mapper) {
		this(
				users,
				writingDrafts,
				assignments,
				classrooms,
				classroomMembers,
				examVersions,
				attempts,
				preExamService,
				finalizationService,
				mapper,
				java.time.Clock.systemUTC());
	}

	WritingDraftService(
			UserRepository users,
			WritingDraftRepository writingDrafts,
			AssignmentRepository assignments,
			ClassroomRepository classrooms,
			ClassroomMemberRepository classroomMembers,
			ExamVersionRepository examVersions,
			AttemptRepository attempts,
			StudentPreExamService preExamService,
			AttemptFinalizationService finalizationService,
			ObjectMapper mapper,
			java.time.Clock clock) {
		this.users = users;
		this.writingDrafts = writingDrafts;
		this.assignments = assignments;
		this.classrooms = classrooms;
		this.classroomMembers = classroomMembers;
		this.examVersions = examVersions;
		this.attempts = attempts;
		this.preExamService = preExamService;
		this.finalizationService = finalizationService;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public WritingDraftResponse getDraft(long studentId, long assignmentId) {
		AssignmentResolution resolution = validateStudentAndAssignment(studentId, assignmentId);
		AttemptEntity attempt = resolution.attempt();
		WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
		return buildResponse(assignmentId, draft, attempt, resolution.context());
	}

	@Transactional
	public WritingDraftResponse startOrResumeAttempt(long studentId, long assignmentId) {
		// Concurrent starts need a stable row to lock before an attempt exists.
		users.findByIdForUpdate(studentId);
		AssignmentResolution resolution = lockAndValidateAssignment(studentId, assignmentId);
		if (resolution.assignment() == null) {
			WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
			return buildResponse(assignmentId, draft, null, null);
		}
		if (!resolution.context().editable()) {
			AttemptEntity attempt = resolution.attempt();
			WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
			return buildResponse(assignmentId, draft, attempt, resolution.context());
		}

		AttemptEntity attempt = ensureInProgressAttempt(studentId, resolution.assignment(), resolution.attempt());
		WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
		return buildResponse(assignmentId, draft, attempt, resolution.context());
	}

	@Transactional
	public WritingDraftResponse saveDraft(long studentId, long assignmentId, SaveWritingDraftRequest request) {
		AssignmentResolution resolution = lockAndValidateAssignment(studentId, assignmentId);
		WritingAssignmentContext context = resolution.context();
		if (context != null && !context.editable()) {
			throw new WritingDraftException(
					DraftErrorCode.SUBMISSION_FINALIZED,
					"Submitted or timed-out assignments cannot be modified.");
		}

		String content = request.content();
		int wordCount = countWords(content);

		try {
			Optional<WritingDraftEntity> existingOpt =
					writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId);
			WritingDraftEntity savedDraft;
			if (existingOpt.isPresent()) {
				WritingDraftEntity existing = existingOpt.get();
				if (request.expectedVersion() != null
						&& !request.expectedVersion().equals(existing.getVersion())) {
					throw new WritingDraftException(
							DraftErrorCode.VERSION_CONFLICT,
							"A newer draft version already exists on the server.");
				}
				existing.updateDraft(content, wordCount);
				existing.touchUpdatedAt(Instant.now(clock));
				savedDraft = writingDrafts.saveAndFlush(existing);
			} else {
				if (request.expectedVersion() != null && request.expectedVersion() != 0L) {
					throw new WritingDraftException(
							DraftErrorCode.VERSION_CONFLICT,
							"Draft version mismatch for initial save.");
				}
				WritingDraftEntity created = new WritingDraftEntity(studentId, assignmentId, content, wordCount);
				savedDraft = writingDrafts.saveAndFlush(created);
			}

			AttemptEntity attempt = resolution.attempt();
			if (resolution.assignment() != null) {
				attempt = ensureInProgressAttempt(studentId, resolution.assignment(), attempt);
				String answersJson = sanitizeAnswersJson(request.answers(), context);
				attempt.saveProgress(answersJson, request.remainingSeconds());
				attempt = attempts.saveAndFlush(attempt);
			}

			return buildResponse(assignmentId, savedDraft, attempt, context);
		} catch (ObjectOptimisticLockingFailureException | DataIntegrityViolationException exception) {
			throw new WritingDraftException(
					DraftErrorCode.VERSION_CONFLICT,
					"Draft was updated concurrently. Please reload the latest version.");
		}
	}

	@Transactional
	public WritingDraftResponse pauseAttempt(long studentId, long assignmentId, PauseAttemptRequest request) {
		AssignmentResolution resolution = lockAndValidateAssignment(studentId, assignmentId);
		if (resolution.assignment() == null) {
			WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
			return buildResponse(assignmentId, draft, null, null);
		}
		if (!resolution.context().editable()) {
			WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
			return buildResponse(assignmentId, draft, resolution.attempt(), resolution.context());
		}

		AttemptEntity attempt = ensureInProgressAttempt(studentId, resolution.assignment(), resolution.attempt());
		String answersJson = request == null ? null : sanitizeAnswersJson(request.answers(), resolution.context());
		Integer remainingSeconds = request == null ? null : request.remainingSeconds();
		attempt.saveProgress(answersJson, remainingSeconds);
		attempt = attempts.saveAndFlush(attempt);

		WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
		return buildResponse(assignmentId, draft, attempt, resolution.context());
	}

	@Transactional
	public WritingDraftResponse submitAttempt(long studentId, long assignmentId, SubmitAttemptRequest request) {
		// Acquire pessimistic row lock BEFORE reading the attempt into Hibernate's L1 cache
		// so concurrent submissions always see the latest committed attempt status.
		AttemptEntity lockedAttempt = (assignmentId > 0)
				? attempts.findWithLockByAssignmentIdAndStudentId(assignmentId, studentId).orElse(null)
				: null;

		AssignmentResolution resolution = validateStudentAndAssignment(studentId, assignmentId, true);
		if (resolution.assignment() == null) {
			throw new WritingDraftException(
					DraftErrorCode.INVALID_ASSIGNMENT,
					"Assignment record is required to submit.");
		}
		if (lockedAttempt == null) {
			lockedAttempt = resolution.attempt();
		}

		Instant now = Instant.now(clock);
		boolean clientTimedOut = request != null && request.timedOut();

		if (lockedAttempt != null && lockedAttempt.isFinalized()) {
			if (clientTimedOut && "timed_out".equals(lockedAttempt.getStatus())) {
				WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);
				return buildResponse(assignmentId, draft, lockedAttempt, withEditable(resolution.context(), false));
			}
			throw new WritingDraftException(
					DraftErrorCode.SUBMISSION_FINALIZED,
					"Assignment has already been submitted.");
		}

		AttemptEntity attempt = ensureInProgressAttempt(studentId, resolution.assignment(), lockedAttempt);
		WritingDraftEntity draft = writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId).orElse(null);

		boolean serverExpired = attempt.isExpired(now);
		boolean isTimedOut = serverExpired || clientTimedOut;

		if (isTimedOut) {
			// When server deadline has already passed, finalize the latest server-saved draft as-is.
			if (!serverExpired && request != null && request.answers() != null) {
				String answersJson = sanitizeAnswersJson(request.answers(), resolution.context());
				attempt.saveProgress(answersJson, 0);
			}
			Instant cutoff = attempt.getDeadlineAt() != null ? attempt.getDeadlineAt() : now;
			attempt = finalizationService.finalizeLockedAttempt(attempt, "timed_out", cutoff, 0);
			return buildResponse(assignmentId, draft, attempt, withEditable(resolution.context(), false));
		}

		if (request != null && request.answers() != null) {
			String answersJson = sanitizeAnswersJson(request.answers(), resolution.context());
			attempt.saveProgress(answersJson, request.remainingSeconds());
		}

		String draftContent = draft == null ? "" : draft.getContent();
		if (request != null && request.content() != null) {
			draftContent = request.content();
			int wordCount = countWords(draftContent);
			if (draft != null) {
				draft.updateDraft(draftContent, wordCount);
				draft = writingDrafts.saveAndFlush(draft);
			} else {
				draft = writingDrafts.saveAndFlush(new WritingDraftEntity(studentId, assignmentId, draftContent, wordCount));
			}
		}

		Map<String, String> finalAnswers = parseAnswersMap(attempt.getAnswers());
		validateSubmission(resolution.context(), finalAnswers, draftContent);

		Integer finalRemaining = request == null ? attempt.getRemainingSeconds() : request.remainingSeconds();
		attempt = finalizationService.finalizeLockedAttempt(attempt, "submitted", now, finalRemaining);

		return buildResponse(assignmentId, draft, attempt, withEditable(resolution.context(), false));
	}

	private void validateSubmission(
			WritingAssignmentContext context,
			Map<String, String> answers,
			String draftContent) {
		if (context == null) {
			return;
		}
		List<ExamQuestionItem> questions = context.questions();
		if (questions != null && !questions.isEmpty()) {
			List<Integer> invalidQuestions = new ArrayList<>();
			for (int i = 0; i < questions.size(); i++) {
				ExamQuestionItem q = questions.get(i);
				int questionNumber = i + 1;
				String answer = answers == null ? null : answers.get(q.id());
				if (answer == null || answer.trim().isEmpty()) {
					invalidQuestions.add(questionNumber);
					continue;
				}
				if (q.options() != null && !q.options().isEmpty()) {
					if (!q.options().containsKey(answer.trim())) {
						invalidQuestions.add(questionNumber);
					}
				} else if (q.minWords() != null || q.maxWords() != null) {
					int wc = countWords(answer);
					if ((q.minWords() != null && wc < q.minWords())
							|| (q.maxWords() != null && wc > q.maxWords())) {
						invalidQuestions.add(questionNumber);
					}
				}
			}
			if (!invalidQuestions.isEmpty()) {
				String numbers = invalidQuestions.stream()
						.map(String::valueOf)
						.collect(java.util.stream.Collectors.joining(", "));
				throw new WritingDraftException(
						DraftErrorCode.VALIDATION_FAILED,
						"Submission blocked: " + invalidQuestions.size()
								+ " question(s) incomplete or invalid (Questions: " + numbers + ").");
			}
			return;
		}

		// Standalone writing assignment validation
		if (draftContent == null || draftContent.trim().isEmpty()) {
			throw new WritingDraftException(
					DraftErrorCode.VALIDATION_FAILED,
					"Submission blocked: writing answer cannot be empty.");
		}
		int wordCount = countWords(draftContent);
		if (context.minWords() != null && wordCount < context.minWords()) {
			throw new WritingDraftException(
					DraftErrorCode.VALIDATION_FAILED,
					"Submission blocked: answer must be at least " + context.minWords() + " words.");
		}
		if (context.maxWords() != null && wordCount > context.maxWords()) {
			throw new WritingDraftException(
					DraftErrorCode.VALIDATION_FAILED,
					"Submission blocked: answer must not exceed " + context.maxWords() + " words.");
		}
	}

	private AttemptEntity ensureInProgressAttempt(
			long studentId, AssignmentEntity assignment, AttemptEntity existingAttempt) {
		Instant now = Instant.now(clock);
		boolean isExam = "exam".equalsIgnoreCase(assignment.getMode());
		Integer initialRemaining = isExam ? assignment.getDurationSeconds() : null;
		Instant deadlineAt = null;
		if (isExam && assignment.getDurationSeconds() != null && assignment.getDurationSeconds() > 0) {
			deadlineAt = now.plusSeconds(assignment.getDurationSeconds());
			if (assignment.getDueAt() != null
					&& assignment.getDueAt().isAfter(now)
					&& assignment.getDueAt().isBefore(deadlineAt)) {
				deadlineAt = assignment.getDueAt();
			}
		}

		if (existingAttempt == null) {
			AttemptEntity created = AttemptEntity.start(
					assignment.getId(),
					assignment.getClassroomId(),
					studentId,
					now,
					deadlineAt,
					initialRemaining);
			return attempts.saveAndFlush(created);
		}
		if ("awaiting_permission".equals(existingAttempt.getStatus())) {
			existingAttempt.transitionToInProgress(now, deadlineAt, initialRemaining);
			return attempts.saveAndFlush(existingAttempt);
		}
		return existingAttempt;
	}

	private AssignmentResolution validateStudentAndAssignment(long studentId, long assignmentId) {
		return validateStudentAndAssignment(studentId, assignmentId, false);
	}

	private AssignmentResolution lockAndValidateAssignment(long studentId, long assignmentId) {
		if (assignmentId > 0) {
			// Lock before loading the attempt into the persistence context. Serialize
			// autosave/pause with submit so a stale save cannot replace the snapshot.
			attempts.findWithLockByAssignmentIdAndStudentId(assignmentId, studentId);
		}
		return validateStudentAndAssignment(studentId, assignmentId, true);
	}

	private AssignmentResolution validateStudentAndAssignment(long studentId, long assignmentId, boolean attemptLocked) {
		if (assignmentId <= 0) {
			throw new WritingDraftException(
					DraftErrorCode.INVALID_ASSIGNMENT,
					"Assignment ID must be positive.");
		}

		users.findById(studentId)
				.filter(user -> "student".equals(user.getRole()) && "active".equals(user.getStatus()))
				.orElseThrow(() -> new WritingDraftException(
						DraftErrorCode.STUDENT_NOT_ACTIVE,
						"Active student account is required."));

		Optional<AssignmentEntity> assignmentOpt = assignments.findById(assignmentId);
		if (assignmentOpt.isEmpty()) {
			return new AssignmentResolution(null, null, null);
		}

		AssignmentEntity assignment = assignmentOpt.get();
		AttemptEntity attempt = attempts.findByAssignmentIdAndStudentId(assignmentId, studentId).orElse(null);
		if (!assignment.isActive() && (attempt == null || attempt.getStartedAt() == null)) {
			throw new WritingDraftException(
					DraftErrorCode.ASSIGNMENT_FORBIDDEN,
					"This assignment has been withdrawn by the teacher.");
		}
		ClassroomEntity classroom = classrooms.findById(assignment.getClassroomId())
				.filter(c -> c.getArchivedAt() == null)
				.orElseThrow(() -> new WritingDraftException(
						DraftErrorCode.ASSIGNMENT_FORBIDDEN,
						"Assignment classroom is unavailable."));

		boolean enrolled = classroomMembers.existsById(
				new ClassroomMemberId(assignment.getClassroomId(), studentId));
		if (!enrolled) {
			throw new WritingDraftException(
					DraftErrorCode.ASSIGNMENT_FORBIDDEN,
					"You are not enrolled in this assignment's classroom.");
		}

		Optional<ExamVersionEntity> examVersionOpt = examVersions.findById(assignment.getExamVersionId());
		String title = examVersionOpt
				.map(ExamVersionEntity::getTitle)
				.orElse("Bài tập #" + assignmentId);
		String instructions = examVersionOpt
				.map(ExamVersionEntity::getInstructions)
				.filter(text -> text != null && !text.isBlank())
				.orElse(null);
		String prompt = examVersionOpt
				.map(this::extractWritingPrompt)
				.orElse(null);
		List<ExamQuestionItem> questions = examVersionOpt
				.map(this::extractQuestions)
				.orElse(List.of());
		List<ExamSectionItem> sections = examVersionOpt
				.map(this::extractSections)
				.orElse(List.of());

		boolean isExam = "exam".equalsIgnoreCase(assignment.getMode());
		WordRange wordRange = isExam
				? new WordRange(null, null)
				: examVersionOpt
						.map(version -> preExamService.extractWordRange(version.getExamLayout(), version.getQuestions()))
						.orElse(new WordRange(null, null));

		if (attempt != null && attempt.isExpired(Instant.now(clock)) && finalizationService != null) {
			attempt = attemptLocked
					? finalizationService.finalizeLockedAttempt(attempt, "timed_out", attempt.getDeadlineAt(), 0)
					: finalizationService.finalizeIfExpired(attempt.getId());
		}
		boolean editable = attempt == null || !attempt.isFinalized();

		WritingAssignmentContext context = new WritingAssignmentContext(
				assignment.getId(),
				classroom.getId(),
				TeacherDashboardService.extractCode(classroom.getName(), classroom.getId()),
				TeacherDashboardService.extractDisplayName(classroom.getName()),
				title,
				instructions,
				prompt,
				wordRange.min(),
				wordRange.max(),
				isExam ? "exam" : "practice",
				isExam ? assignment.getDurationSeconds() : null,
				assignment.getDueAt(),
				isExam && assignment.isMonitorTab(),
				isExam && assignment.isRecordingRequired(),
				editable,
				questions,
				sections);

		return new AssignmentResolution(assignment, attempt, context);
	}

	private List<ExamQuestionItem> extractQuestions(ExamVersionEntity version) {
		String questionsJson = version.getQuestions();
		if (questionsJson == null || questionsJson.isBlank()) {
			return List.of();
		}
		try {
			JsonNode array = mapper.readTree(questionsJson);
			if (!array.isArray()) {
				return List.of();
			}
			List<ExamQuestionItem> items = new ArrayList<>();
			for (JsonNode node : array) {
				String id = node.path("id").asString("");
				String prompt = node.path("prompt").asString("");
				if (id.isBlank() || prompt.isBlank()) {
					continue;
				}
				String type = node.path("type").asString("MULTIPLE_CHOICE");
				String topic = node.path("topic").asString("");
				BigDecimal points = node.hasNonNull("points") && node.get("points").isNumber()
						? node.get("points").decimalValue()
						: null;
				Map<String, String> options = new LinkedHashMap<>();
				JsonNode optionsNode = node.get("options");
				if (optionsNode != null && optionsNode.isObject()) {
					optionsNode.properties().forEach(entry ->
							options.put(entry.getKey(), entry.getValue().asString("")));
				}
				String hint = node.hasNonNull("hint") ? node.get("hint").asString(null) : null;
				Integer minWords = readPositiveInt(node, "minWords", "min_words");
				Integer maxWords = readPositiveInt(node, "maxWords", "max_words");
				if (minWords == null && maxWords == null && "ESSAY".equalsIgnoreCase(type)) {
					WordRange fromPrompt = StudentPreExamService.parseEssayWordLimitsFromPrompt(prompt);
					if (fromPrompt != null) {
						minWords = fromPrompt.min();
						maxWords = fromPrompt.max();
					}
				}
				items.add(new ExamQuestionItem(id, type, prompt, topic, points, options, hint, minWords, maxWords));
			}
			return items;
		} catch (JacksonException ignored) {
			return List.of();
		}
	}

	private List<ExamSectionItem> extractSections(ExamVersionEntity version) {
		String layoutJson = version.getExamLayout();
		if (layoutJson == null || layoutJson.isBlank()) {
			return List.of();
		}
		try {
			JsonNode layout = mapper.readTree(layoutJson);
			JsonNode sectionsNode = layout.path("sections");
			if (!sectionsNode.isArray()) {
				return List.of();
			}
			List<ExamSectionItem> items = new ArrayList<>();
			for (JsonNode section : sectionsNode) {
				BigDecimal points = section.hasNonNull("points") && section.get("points").isNumber()
						? section.get("points").decimalValue()
						: null;
				items.add(new ExamSectionItem(
						section.path("code").asString(""),
						section.path("part").asString(""),
						section.path("title").asString(""),
						section.path("firstQuestion").asInt(0),
						section.path("lastQuestion").asInt(0),
						points,
						section.hasNonNull("readingPassage") ? section.get("readingPassage").asString(null) : null,
						section.hasNonNull("listeningScript")));
			}
			return items;
		} catch (JacksonException ignored) {
			return List.of();
		}
	}

	private String extractWritingPrompt(ExamVersionEntity version) {
		String questionsJson = version.getQuestions();
		if (questionsJson != null && !questionsJson.isBlank()) {
			try {
				JsonNode questions = mapper.readTree(questionsJson);
				if (questions.isArray()) {
					List<String> essayPrompts = new ArrayList<>();
					for (JsonNode question : questions) {
						String type = question.path("type").asString("");
						if ("ESSAY".equalsIgnoreCase(type)) {
							String promptText = question.path("prompt").asString("").trim();
							if (!promptText.isEmpty()) {
								essayPrompts.add(promptText);
							}
						}
					}
					if (!essayPrompts.isEmpty()) {
						return String.join("\n\n", essayPrompts);
					}
				}
			} catch (JacksonException ignored) {
				// Fall back to instructions when questions JSON cannot be parsed.
			}
		}

		String instructions = version.getInstructions();
		if (instructions != null && !instructions.isBlank()) {
			return instructions.trim();
		}
		return null;
	}

	private String sanitizeAnswersJson(Map<String, String> rawAnswers, WritingAssignmentContext context) {
		if (rawAnswers == null) {
			return null;
		}
		Map<String, ExamQuestionItem> questionById = new LinkedHashMap<>();
		if (context != null && context.questions() != null) {
			for (ExamQuestionItem q : context.questions()) {
				questionById.put(q.id(), q);
			}
		}

		Map<String, String> validAnswers = new LinkedHashMap<>();
		for (Map.Entry<String, String> entry : rawAnswers.entrySet()) {
			String questionId = entry.getKey();
			String answer = entry.getValue();
			if (questionId == null || answer == null) {
				continue;
			}
			String trimmed = answer.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			ExamQuestionItem question = questionById.get(questionId);
			if (question == null) {
				continue;
			}
			if (question.options() != null && !question.options().isEmpty()) {
				if (question.options().containsKey(trimmed)) {
					validAnswers.put(questionId, trimmed);
				}
			} else {
				String bounded = trimmed.length() > MAX_WRITTEN_ANSWER_LENGTH
						? trimmed.substring(0, MAX_WRITTEN_ANSWER_LENGTH)
						: trimmed;
				validAnswers.put(questionId, bounded);
			}
		}
		return mapper.writeValueAsString(validAnswers);
	}

	private Map<String, String> parseAnswersMap(String answersJson) {
		if (answersJson == null || answersJson.isBlank()) {
			return Map.of();
		}
		try {
			Map<String, String> parsed = mapper.readValue(answersJson, STRING_MAP_TYPE);
			return parsed == null ? Map.of() : parsed;
		} catch (JacksonException ignored) {
			return Map.of();
		}
	}

	private static Integer readPositiveInt(JsonNode node, String primaryKey, String fallbackKey) {
		JsonNode target = node.hasNonNull(primaryKey) ? node.get(primaryKey) : node.get(fallbackKey);
		if (target != null && target.isNumber() && target.intValue() > 0) {
			return target.intValue();
		}
		return null;
	}

	private WritingDraftResponse buildResponse(
			long assignmentId,
			WritingDraftEntity draft,
			AttemptEntity attempt,
			WritingAssignmentContext context) {
		Long draftId = draft == null ? null : draft.getId();
		String content = draft == null ? "" : draft.getContent();
		int wordCount = draft == null ? 0 : draft.getWordCount();
		long version = draft == null ? 0L : draft.getVersion();
		Instant savedAt = draft == null ? null : draft.getUpdatedAt();

		Long attemptId = attempt == null ? null : attempt.getId();
		String attemptStatus = attempt == null ? null : attempt.getStatus();
		Instant submittedAt = attempt == null ? null : attempt.getSubmittedAt();
		Instant deadlineAt = attempt == null ? null : attempt.getDeadlineAt();
		Integer remainingSeconds;
		if (context != null && "exam".equals(context.mode())) {
			if (attempt != null && attempt.isFinalized()) {
				remainingSeconds = 0;
			} else if (deadlineAt != null) {
				long millisLeft = Math.max(0L, java.time.Duration.between(Instant.now(clock), deadlineAt).toMillis());
				int deadlineRemaining = (int) Math.min(Integer.MAX_VALUE, millisLeft == 0 ? 0 : (millisLeft + 999) / 1000);
				Integer savedRemaining = attempt != null ? attempt.getRemainingSeconds() : null;
				remainingSeconds = savedRemaining != null ? Math.min(savedRemaining, deadlineRemaining) : deadlineRemaining;
			} else if (attempt != null && attempt.getRemainingSeconds() != null) {
				remainingSeconds = attempt.getRemainingSeconds();
			} else {
				remainingSeconds = context.durationSeconds();
			}
		} else {
			remainingSeconds = attempt != null ? attempt.getRemainingSeconds() : null;
		}
		Map<String, String> answers = attempt == null ? Map.of() : parseAnswersMap(attempt.getAnswers());

		return new WritingDraftResponse(
				draftId,
				assignmentId,
				content,
				wordCount,
				version,
				savedAt,
				attemptId,
				attemptStatus,
				remainingSeconds,
				submittedAt,
				deadlineAt,
				answers,
				context);
	}

	private static WritingAssignmentContext withEditable(WritingAssignmentContext context, boolean editable) {
		if (context == null) {
			return null;
		}
		return new WritingAssignmentContext(
				context.id(),
				context.classroomId(),
				context.classroomCode(),
				context.classroomName(),
				context.title(),
				context.instructions(),
				context.prompt(),
				context.minWords(),
				context.maxWords(),
				context.mode(),
				context.durationSeconds(),
				context.dueAt(),
				context.monitorTab(),
				context.cameraRequired(),
				editable,
				context.questions(),
				context.sections());
	}

	static int countWords(String content) {
		if (content == null) {
			return 0;
		}
		String trimmed = content.trim();
		if (trimmed.isEmpty()) {
			return 0;
		}
		return trimmed.split("\\s+").length;
	}

	private record AssignmentResolution(
			AssignmentEntity assignment,
			AttemptEntity attempt,
			WritingAssignmentContext context) {
	}
}
