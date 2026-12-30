package com.wisefi.api.notification.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.notification.dto.NotificationMetadata;
import com.wisefi.api.notification.dto.response.MarkAllNotificationsReadResponse;
import com.wisefi.api.notification.dto.response.NotificationFeedResponse;
import com.wisefi.api.notification.dto.response.NotificationItemResponse;
import com.wisefi.api.notification.dto.response.NotificationReadResponse;
import com.wisefi.api.notification.entity.NotificationEntity;
import com.wisefi.api.notification.model.NotificationType;
import com.wisefi.api.notification.repository.NotificationContextRepository;
import com.wisefi.api.notification.repository.NotificationContextRepository.AssignmentContextRow;
import com.wisefi.api.notification.repository.NotificationContextRepository.AttemptRecipientRow;
import com.wisefi.api.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class NotificationService {
	private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);
	private static final Set<String> VALID_FILTERS = Set.of("all", "unread");
	private static final int MAX_LIMIT = 100;

	private final NotificationRepository notifications;
	private final NotificationContextRepository context;
	private final ObjectMapper mapper;
	private final Clock clock;

	@Autowired
	public NotificationService(
			NotificationRepository notifications,
			NotificationContextRepository context,
			ObjectMapper mapper) {
		this(notifications, context, mapper, Clock.systemUTC());
	}

	public NotificationService(
			NotificationRepository notifications,
			NotificationContextRepository context,
			ObjectMapper mapper,
			Clock clock) {
		this.notifications = notifications;
		this.context = context;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public NotificationFeedResponse getFeed(long userId, String role, String rawFilter, int rawLimit) {
		String filter = normalizeFilter(rawFilter);
		int limit = Math.max(1, Math.min(rawLimit, MAX_LIMIT));
		PageRequest pageRequest = PageRequest.of(0, limit + 1);

		List<NotificationEntity> fetched = "unread".equals(filter)
				? notifications.findUnreadByRecipient(userId, role, pageRequest)
				: notifications.findByRecipient(userId, role, pageRequest);

		boolean hasMore = fetched.size() > limit;
		List<NotificationItemResponse> items = (hasMore ? fetched.subList(0, limit) : fetched).stream()
				.map(this::toItemResponse)
				.toList();
		long unreadCount = notifications.countUnreadByRecipient(userId, role);

		return new NotificationFeedResponse(unreadCount, hasMore, items);
	}

	@Transactional
	public Optional<NotificationReadResponse> markAsRead(long userId, String role, long notificationId) {
		return notifications.findByIdAndRecipientIdAndRole(notificationId, userId, role)
				.map(entity -> {
					if (!entity.isRead()) {
						entity.markAsRead();
						notifications.saveAndFlush(entity);
					}
					long unreadCount = notifications.countUnreadByRecipient(userId, role);
					return new NotificationReadResponse(toItemResponse(entity), unreadCount);
				});
	}

	@Transactional
	public MarkAllNotificationsReadResponse markAllAsRead(long userId, String role) {
		int updated = notifications.markAllReadByRecipient(userId, role);
		return new MarkAllNotificationsReadResponse(updated, 0L);
	}

	/**
	 * AC1: Teacher assigns a new assignment to one or more classes -> enrolled students receive:
	 * "You have a new assignment from [Teacher Name]".
	 */
	@Transactional
	public void notifyAssignmentsCreated(
			long teacherId,
			String assignmentTitle,
			List<AssignmentEntity> createdAssignments) {
		if (createdAssignments == null || createdAssignments.isEmpty()) {
			return;
		}
		String teacherName = context.findUserFullName(teacherId).orElse("Giáo viên");
		Instant now = Instant.now(clock);

		for (AssignmentEntity assignment : createdAssignments) {
			if (assignment.getId() == null) continue;
			long classroomId = assignment.getClassroomId();
			String classroomRawName = context.findClassroomRawName(classroomId).orElse("");
			String classroomCode = NotificationContextRepository.extractClassroomCode(classroomRawName, classroomId);
			List<Long> studentIds = context.findActiveStudentIdsInClassroom(classroomId);

			NotificationMetadata metadata = new NotificationMetadata(
					teacherName,
					assignmentTitle,
					null,
					assignment.getId(),
					null,
					classroomId,
					classroomCode,
					assignment.getDueAt()
			);
			String message = "Bạn có bài tập mới từ " + teacherName;
			String targetUrl = "/assignments/" + assignment.getId() + "/pre-exam";

			for (long studentId : studentIds) {
				String dedupeKey = NotificationType.ASSIGNMENT_CREATED.name()
						+ ":" + studentId + ":" + assignment.getId();
				saveDeduplicated(
						studentId,
						"student",
						NotificationType.ASSIGNMENT_CREATED,
						"Bài tập mới được giao",
						message,
						metadata,
						targetUrl,
						dedupeKey,
						now
				);
			}
		}
	}

	/**
	 * AC2: Teacher approves and releases submission results -> student receives:
	 * "Results for [Assignment Name] are ready" with link to results view.
	 */
	@Transactional
	public void notifyResultsReadyForAttempts(long assignmentId, Collection<Long> attemptIds) {
		if (attemptIds == null || attemptIds.isEmpty()) {
			return;
		}
		AssignmentContextRow assignment = context.findAssignmentContext(assignmentId).orElse(null);
		if (assignment == null) {
			return;
		}
		List<AttemptRecipientRow> recipients = context.findAttemptsByIds(attemptIds);
		if (recipients.isEmpty()) {
			return;
		}

		String classroomCode = NotificationContextRepository.extractClassroomCode(
				assignment.classroomRawName(), assignment.classroomId());
		String message = "Kết quả bài " + assignment.assignmentTitle() + " đã sẵn sàng";
		String targetUrl = "/assignments/" + assignment.assignmentId() + "/results";
		Instant now = Instant.now(clock);

		for (AttemptRecipientRow recipient : recipients) {
			if (recipient.assignmentId() != assignmentId) continue;
			NotificationMetadata metadata = new NotificationMetadata(
					assignment.teacherName(),
					assignment.assignmentTitle(),
					null,
					assignment.assignmentId(),
					recipient.attemptId(),
					assignment.classroomId(),
					classroomCode,
					assignment.dueAt()
			);
			String dedupeKey = NotificationType.RESULTS_READY.name()
					+ ":" + recipient.studentId() + ":" + recipient.attemptId();
			saveDeduplicated(
					recipient.studentId(),
					"student",
					NotificationType.RESULTS_READY,
					"Kết quả bài làm đã sẵn sàng",
					message,
					metadata,
					targetUrl,
					dedupeKey,
					now
			);
		}
	}

	@Transactional
	public void notifyResultUpdated(long attemptId, long revision) {
		List<AttemptRecipientRow> recipients = context.findAttemptsByIds(List.of(attemptId));
		if (recipients.isEmpty()) return;
		AttemptRecipientRow recipient = recipients.getFirst();
		AssignmentContextRow assignment = context.findAssignmentContext(recipient.assignmentId()).orElse(null);
		if (assignment == null) return;
		String classroomCode = NotificationContextRepository.extractClassroomCode(
				assignment.classroomRawName(), assignment.classroomId());
		NotificationMetadata metadata = new NotificationMetadata(assignment.teacherName(), assignment.assignmentTitle(),
				null, assignment.assignmentId(), attemptId, assignment.classroomId(), classroomCode, assignment.dueAt());
		String dedupeKey = NotificationType.RESULT_UPDATED.name() + ":" + recipient.studentId() + ":" + attemptId + ":" + revision;
		saveDeduplicated(recipient.studentId(), "student", NotificationType.RESULT_UPDATED,
				"Your result was updated", "Your teacher updated the results for " + assignment.assignmentTitle(),
				metadata, "/assignments/" + assignment.assignmentId() + "/results", dedupeKey, Instant.now(clock));
	}

	/**
	 * AC4: AI completes grading a batch of submissions -> teacher receives:
	 * "[Count] submissions are ready for review" with link to pending review list.
	 */
	@Transactional
	public void notifyAiGradingReadyForCompletedAttempts(Collection<Long> completedAttemptIds) {
		if (completedAttemptIds == null || completedAttemptIds.isEmpty()) {
			return;
		}
		List<AttemptRecipientRow> rows = context.findAttemptsByIds(completedAttemptIds);
		Map<Long, List<AttemptRecipientRow>> examAttemptsByAssignment = new LinkedHashMap<>();
		for (AttemptRecipientRow row : rows) {
			if ("exam".equalsIgnoreCase(row.assignmentMode())) {
				examAttemptsByAssignment
						.computeIfAbsent(row.assignmentId(), ignored -> new java.util.ArrayList<>())
						.add(row);
			}
		}
		for (Map.Entry<Long, List<AttemptRecipientRow>> entry : examAttemptsByAssignment.entrySet()) {
			Long lastAttemptId = entry.getValue().getLast().attemptId();
			notifyAiGradingBatchReady(entry.getKey(), entry.getValue().size(), lastAttemptId);
		}
	}

	@Transactional
	public void notifyAiGradingBatchReady(long assignmentId, int batchCount, Long sampleSubmissionId) {
		if (batchCount <= 0) {
			return;
		}
		AssignmentContextRow assignment = context.findAssignmentContext(assignmentId).orElse(null);
		if (assignment == null) {
			return;
		}
		String classroomCode = NotificationContextRepository.extractClassroomCode(
				assignment.classroomRawName(), assignment.classroomId());
		String targetUrl = "/classes/" + assignment.classroomId()
				+ "/assignments/" + assignment.assignmentId()
				+ "/submissions?status=pending_review";
		Instant now = Instant.now(clock);

		List<NotificationEntity> unreadExisting = notifications.findUnreadTeacherNotificationsForTarget(
				assignment.teacherId(),
				NotificationType.AI_GRADING_READY.name(),
				targetUrl,
				PageRequest.of(0, 1));

		if (!unreadExisting.isEmpty()) {
			NotificationEntity existing = unreadExisting.getFirst();
			NotificationMetadata prevMeta = parseMetadata(existing.getMetadata());
			int previousCount = prevMeta.submissionCount() != null && prevMeta.submissionCount() > 0
					? prevMeta.submissionCount()
					: 0;
			int mergedCount = previousCount + batchCount;
			NotificationMetadata nextMeta = new NotificationMetadata(
					assignment.teacherName(),
					assignment.assignmentTitle(),
					mergedCount,
					assignment.assignmentId(),
					sampleSubmissionId != null ? sampleSubmissionId : prevMeta.submissionId(),
					assignment.classroomId(),
					classroomCode,
					assignment.dueAt()
			);
			existing.updateBatchContent(
					mergedCount + " bài nộp đã sẵn sàng để duyệt",
					serializeMetadata(nextMeta),
					now
			);
			notifications.save(existing);
			return;
		}

		NotificationMetadata metadata = new NotificationMetadata(
				assignment.teacherName(),
				assignment.assignmentTitle(),
				batchCount,
				assignment.assignmentId(),
				sampleSubmissionId,
				assignment.classroomId(),
				classroomCode,
				assignment.dueAt()
		);
		notifications.save(new NotificationEntity(
				assignment.teacherId(),
				"teacher",
				NotificationType.AI_GRADING_READY.name(),
				"AI đã chấm xong lô bài nộp",
				batchCount + " bài nộp đã sẵn sàng để duyệt",
				serializeMetadata(metadata),
				targetUrl,
				null,
				now
		));
	}

	/**
	 * AC6: Student joins a class successfully ->
	 * - Student receives: "You have joined [Class Name]" -> /classes/{classId}
	 * - Teacher receives: "[Student Name] has joined [Class Name]" -> /classes/{classId}/students
	 */
	@Transactional
	public void notifyClassJoined(
			long studentId,
			String studentName,
			long teacherId,
			String teacherName,
			long classroomId,
			String classroomCode,
			String classroomName) {
		Instant now = Instant.now(clock);
		String resolvedClassName = classroomName == null || classroomName.isBlank()
				? (classroomCode == null || classroomCode.isBlank() ? "CLS-" + classroomId : classroomCode)
				: classroomName.trim();
		String resolvedStudentName = studentName == null || studentName.isBlank()
				? "Học sinh"
				: studentName.trim();
		String resolvedTeacherName = teacherName == null || teacherName.isBlank()
				? "Giáo viên"
				: teacherName.trim();

		NotificationMetadata metadata = new NotificationMetadata(
				resolvedTeacherName,
				null,
				null,
				null,
				null,
				classroomId,
				classroomCode,
				null
		);

		String studentDedupeKey = NotificationType.CLASS_JOINED.name()
				+ ":" + studentId + ":" + classroomId;
		saveDeduplicated(
				studentId,
				"student",
				NotificationType.CLASS_JOINED,
				"Tham gia lớp học thành công",
				"Bạn đã tham gia lớp " + resolvedClassName,
				metadata,
				"/classes/" + classroomId,
				studentDedupeKey,
				now
		);

		String teacherDedupeKey = NotificationType.STUDENT_JOINED_CLASS.name()
				+ ":" + teacherId + ":" + classroomId + ":" + studentId;
		saveDeduplicated(
				teacherId,
				"teacher",
				NotificationType.STUDENT_JOINED_CLASS,
				"Học sinh mới tham gia lớp",
				resolvedStudentName + " đã tham gia lớp " + resolvedClassName,
				metadata,
				"/classes/" + classroomId + "/students",
				teacherDedupeKey,
				now
		);
	}

	@Transactional
	public boolean createDeduplicatedNotification(
			long recipientId,
			String role,
			NotificationType type,
			String title,
			String message,
			NotificationMetadata metadata,
			String targetUrl,
			String dedupeKey,
			Instant createdAt) {
		return saveDeduplicated(recipientId, role, type, title, message, metadata, targetUrl, dedupeKey, createdAt);
	}

	private boolean saveDeduplicated(
			long recipientId,
			String role,
			NotificationType type,
			String title,
			String message,
			NotificationMetadata metadata,
			String targetUrl,
			String dedupeKey,
			Instant createdAt) {
		if (dedupeKey != null && notifications.existsByDedupeKey(dedupeKey)) {
			return false;
		}
		try {
			notifications.saveAndFlush(new NotificationEntity(
					recipientId,
					role,
					type.name(),
					title,
					message,
					serializeMetadata(metadata),
					targetUrl,
					dedupeKey,
					createdAt != null ? createdAt : Instant.now(clock)
			));
			return true;
		} catch (DataIntegrityViolationException duplicate) {
			LOG.debug("Skipped duplicate notification for dedupeKey={}", dedupeKey);
			return false;
		}
	}

	private NotificationItemResponse toItemResponse(NotificationEntity entity) {
		return new NotificationItemResponse(
				entity.getId(),
				entity.getRecipientId(),
				entity.getRole(),
				entity.getType(),
				entity.getTitle(),
				entity.getMessage(),
				parseMetadata(entity.getMetadata()),
				entity.getTargetUrl(),
				entity.isRead(),
				entity.getCreatedAt()
		);
	}

	private String serializeMetadata(NotificationMetadata metadata) {
		if (metadata == null) {
			return "{}";
		}
		try {
			return mapper.writeValueAsString(metadata);
		} catch (JacksonException failure) {
			return "{}";
		}
	}

	private NotificationMetadata parseMetadata(String rawJson) {
		if (rawJson == null || rawJson.isBlank()) {
			return new NotificationMetadata(null, null, null, null, null, null, null, null);
		}
		try {
			return mapper.readValue(rawJson, NotificationMetadata.class);
		} catch (JacksonException failure) {
			return new NotificationMetadata(null, null, null, null, null, null, null, null);
		}
	}

	private static String normalizeFilter(String rawFilter) {
		String normalized = rawFilter == null || rawFilter.isBlank()
				? "all"
				: rawFilter.trim().toLowerCase(Locale.ROOT);
		if (!VALID_FILTERS.contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filter must be 'all' or 'unread'.");
		}
		return normalized;
	}
}
