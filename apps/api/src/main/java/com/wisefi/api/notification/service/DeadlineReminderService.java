package com.wisefi.api.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.wisefi.api.notification.dto.NotificationMetadata;
import com.wisefi.api.notification.model.NotificationType;
import com.wisefi.api.notification.repository.DeadlineReminderRepository;
import com.wisefi.api.notification.repository.DeadlineReminderRepository.DeadlineReminderCandidateRow;
import com.wisefi.api.notification.repository.NotificationContextRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeadlineReminderService {
	public static final Duration REMINDER_WINDOW = Duration.ofHours(24);
	private static final Duration STUDENT_SCAN_COOLDOWN = Duration.ofSeconds(45);

	private final DeadlineReminderRepository reminderRepository;
	private final NotificationService notificationService;
	private final Clock clock;
	private final Map<Long, Instant> lastStudentScanAt = new ConcurrentHashMap<>();

	@Autowired
	public DeadlineReminderService(
			DeadlineReminderRepository reminderRepository,
			NotificationService notificationService) {
		this(reminderRepository, notificationService, Clock.systemUTC());
	}

	public DeadlineReminderService(
			DeadlineReminderRepository reminderRepository,
			NotificationService notificationService,
			Clock clock) {
		this.reminderRepository = reminderRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public int scanAndSendUpcomingDeadlineReminders() {
		Instant now = Instant.now(clock);
		Instant windowEnd = now.plus(REMINDER_WINDOW);
		List<DeadlineReminderCandidateRow> candidates =
				reminderRepository.findUnsubmittedDueWithinWindow(now, windowEnd);
		return dispatchCandidates(candidates, now);
	}

	@Transactional
	public int scanForStudentIfDue(long studentId) {
		Instant now = Instant.now(clock);
		Instant previous = lastStudentScanAt.get(studentId);
		if (previous != null && Duration.between(previous, now).compareTo(STUDENT_SCAN_COOLDOWN) < 0) {
			return 0;
		}
		lastStudentScanAt.put(studentId, now);
		List<DeadlineReminderCandidateRow> candidates =
				reminderRepository.findUnsubmittedDueWithinWindowForStudent(
						studentId, now, now.plus(REMINDER_WINDOW));
		return dispatchCandidates(candidates, now);
	}

	public static String buildDedupeKey(long studentId, long assignmentId) {
		return NotificationType.DEADLINE_REMINDER.name() + ":" + studentId + ":" + assignmentId;
	}

	private int dispatchCandidates(List<DeadlineReminderCandidateRow> candidates, Instant now) {
		int sentCount = 0;
		for (DeadlineReminderCandidateRow candidate : candidates) {
			String classroomCode = NotificationContextRepository.extractClassroomCode(
					candidate.classroomRawName(), candidate.classroomId());
			NotificationMetadata metadata = new NotificationMetadata(
					candidate.teacherName(),
					candidate.assignmentTitle(),
					null,
					candidate.assignmentId(),
					candidate.attemptId(),
					candidate.classroomId(),
					classroomCode,
					candidate.dueAt()
			);
			String targetUrl = "in_progress".equalsIgnoreCase(candidate.attemptStatus())
					? "/assignments/" + candidate.assignmentId() + "/editor"
					: "/assignments/" + candidate.assignmentId() + "/pre-exam";
			String message = "Deadline reminder: " + candidate.assignmentTitle()
					+ " is due within 24 hours";
			String dedupeKey = buildDedupeKey(candidate.studentId(), candidate.assignmentId());

			boolean created = notificationService.createDeduplicatedNotification(
					candidate.studentId(),
					"student",
					NotificationType.DEADLINE_REMINDER,
					"Sắp đến hạn nộp bài",
					message,
					metadata,
					targetUrl,
					dedupeKey,
					now
			);
			if (created) {
				sentCount++;
			}
		}
		return sentCount;
	}
}
