package com.wisefi.api.notification.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.notification.entity.NotificationEntity;
import com.wisefi.api.notification.model.NotificationType;
import com.wisefi.api.notification.repository.DeadlineReminderRepository;
import com.wisefi.api.notification.repository.DeadlineReminderRepository.DeadlineReminderCandidateRow;
import com.wisefi.api.notification.repository.NotificationContextRepository;
import com.wisefi.api.notification.repository.NotificationContextRepository.AssignmentContextRow;
import com.wisefi.api.notification.repository.NotificationContextRepository.AttemptRecipientRow;
import com.wisefi.api.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationAndDeadlineServiceTests {
	private static final Instant FIXED_NOW = Instant.parse("2026-12-29T03:00:00Z");

	private NotificationRepository notificationRepository;
	private NotificationContextRepository contextRepository;
	private DeadlineReminderRepository deadlineRepository;
	private NotificationService notificationService;
	private DeadlineReminderService deadlineReminderService;
	private Set<String> persistedDedupeKeys;

	@BeforeEach
	void setUp() {
		notificationRepository = mock(NotificationRepository.class);
		contextRepository = mock(NotificationContextRepository.class);
		deadlineRepository = mock(DeadlineReminderRepository.class);
		persistedDedupeKeys = new HashSet<>();

		when(notificationRepository.existsByDedupeKey(anyString()))
				.thenAnswer(inv -> persistedDedupeKeys.contains(inv.<String>getArgument(0)));
		when(notificationRepository.saveAndFlush(any(NotificationEntity.class)))
				.thenAnswer(inv -> {
					NotificationEntity entity = inv.getArgument(0);
					if (entity.getDedupeKey() != null) {
						persistedDedupeKeys.add(entity.getDedupeKey());
					}
					return entity;
				});
		when(notificationRepository.save(any(NotificationEntity.class)))
				.thenAnswer(inv -> inv.getArgument(0));

		Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
		notificationService = new NotificationService(
				notificationRepository, contextRepository, new ObjectMapper(), clock);
		deadlineReminderService = new DeadlineReminderService(
				deadlineRepository, notificationService, clock);
	}

	@Test
	void ac1_assigningNewAssignmentNotifiesAllActiveEnrolledStudentsWithTeacherName() {
		var assignment = new AssignmentEntity(
				101L, 301L, 10L, "exam", 1800, true, false, false, false,
				Instant.parse("2026-12-30T10:00:00Z"), "general");
		ReflectionTestUtils.setField(assignment, "id", 501L);

		when(contextRepository.findUserFullName(10L)).thenReturn(Optional.of("Đinh Thị Mừng"));
		when(contextRepository.findClassroomRawName(101L)).thenReturn(Optional.of("ENG-10A · Tiếng Anh 10"));
		when(contextRepository.findActiveStudentIdsInClassroom(101L)).thenReturn(List.of(7L, 8L));

		notificationService.notifyAssignmentsCreated(10L, "Unit 4 Midterm Exam", List.of(assignment));

		var captor = ArgumentCaptor.forClass(NotificationEntity.class);
		verify(notificationRepository, times(2)).saveAndFlush(captor.capture());

		List<NotificationEntity> created = captor.getAllValues();
		assertEquals(7L, created.get(0).getRecipientId());
		assertEquals(8L, created.get(1).getRecipientId());
		assertEquals("student", created.get(0).getRole());
		assertEquals(NotificationType.ASSIGNMENT_CREATED.name(), created.get(0).getType());
		assertEquals("You have a new assignment from Đinh Thị Mừng", created.get(0).getMessage());
		assertEquals("/assignments/501/pre-exam", created.get(0).getTargetUrl());
		assertTrue(created.get(0).getMetadata().contains("Unit 4 Midterm Exam"));
	}

	@Test
	void ac2_releasingResultsNotifiesStudentWithExactMessageAndResultsLink() {
		when(contextRepository.findAssignmentContext(501L)).thenReturn(Optional.of(
				new AssignmentContextRow(
						501L, 101L, "ENG-10A · Tiếng Anh 10", 10L,
						"Đinh Thị Mừng", "Unit 4 Midterm Exam", "exam", null)));
		when(contextRepository.findAttemptsByIds(List.of(9001L))).thenReturn(List.of(
				new AttemptRecipientRow(9001L, 501L, 7L, "exam")));

		notificationService.notifyResultsReadyForAttempts(501L, List.of(9001L));

		var captor = ArgumentCaptor.forClass(NotificationEntity.class);
		verify(notificationRepository).saveAndFlush(captor.capture());
		NotificationEntity saved = captor.getValue();

		assertEquals(7L, saved.getRecipientId());
		assertEquals(NotificationType.RESULTS_READY.name(), saved.getType());
		assertEquals("Results for Unit 4 Midterm Exam are ready", saved.getMessage());
		assertEquals("/assignments/501/results", saved.getTargetUrl());
	}

	@Test
	void ac3_deadlineReminderJobNotifiesUnsubmittedStudentsWithin24hAndDeduplicatesRepeatedRuns() {
		Instant dueSoon = FIXED_NOW.plusSeconds(8 * 3600);
		when(deadlineRepository.findUnsubmittedDueWithinWindow(
				FIXED_NOW, FIXED_NOW.plus(DeadlineReminderService.REMINDER_WINDOW)))
				.thenReturn(List.of(
						new DeadlineReminderCandidateRow(
								7L, 501L, 101L, "ENG-10A · Tiếng Anh 10",
								"Đinh Thị Mừng", "Unit 4 Midterm Exam", dueSoon, null, null),
						new DeadlineReminderCandidateRow(
								8L, 501L, 101L, "ENG-10A · Tiếng Anh 10",
								"Đinh Thị Mừng", "Unit 4 Midterm Exam", dueSoon, 9002L, "in_progress")));

		int firstRunCreated = deadlineReminderService.scanAndSendUpcomingDeadlineReminders();
		int secondRunCreated = deadlineReminderService.scanAndSendUpcomingDeadlineReminders();

		assertEquals(2, firstRunCreated);
		assertEquals(0, secondRunCreated, "Repeated scan must deduplicate by (userId, assignmentId, DEADLINE_REMINDER)");

		var captor = ArgumentCaptor.forClass(NotificationEntity.class);
		verify(notificationRepository, times(2)).saveAndFlush(captor.capture());
		assertEquals("/assignments/501/pre-exam", captor.getAllValues().get(0).getTargetUrl());
		assertEquals("/assignments/501/editor", captor.getAllValues().get(1).getTargetUrl());
		assertEquals("DEADLINE_REMINDER:7:501", captor.getAllValues().get(0).getDedupeKey());
	}

	@Test
	void ac4_aiGradingBatchNotifiesTeacherWithSubmissionCountAndPendingReviewUrl() {
		when(contextRepository.findAssignmentContext(501L)).thenReturn(Optional.of(
				new AssignmentContextRow(
						501L, 101L, "ENG-10A · Tiếng Anh 10", 10L,
						"Đinh Thị Mừng", "Unit 4 Midterm Exam", "exam", null)));
		when(notificationRepository.findUnreadTeacherNotificationsForTarget(
				eq(10L), eq(NotificationType.AI_GRADING_READY.name()), anyString(), any()))
				.thenReturn(List.of());

		notificationService.notifyAiGradingBatchReady(501L, 3, 9003L);

		var captor = ArgumentCaptor.forClass(NotificationEntity.class);
		verify(notificationRepository).save(captor.capture());
		NotificationEntity saved = captor.getValue();

		assertEquals(10L, saved.getRecipientId());
		assertEquals("teacher", saved.getRole());
		assertEquals(NotificationType.AI_GRADING_READY.name(), saved.getType());
		assertEquals("3 submissions are ready for review", saved.getMessage());
		assertEquals("/classes/101/assignments/501/submissions?status=pending_review", saved.getTargetUrl());
		assertTrue(saved.getMetadata().contains("\"submissionCount\":3"));
	}

	@Test
	void ac6_classJoinedNotifiesStudentAndTeacherAndDeduplicatesRepeatedCalls() {
		notificationService.notifyClassJoined(
				7L, "Hồ Văn Tiết", 10L, "Đinh Thị Mừng", 101L, "ENG-10A", "Tiếng Anh 10");
		notificationService.notifyClassJoined(
				7L, "Hồ Văn Tiết", 10L, "Đinh Thị Mừng", 101L, "ENG-10A", "Tiếng Anh 10");

		var captor = ArgumentCaptor.forClass(NotificationEntity.class);
		verify(notificationRepository, times(2)).saveAndFlush(captor.capture());

		List<NotificationEntity> created = captor.getAllValues();
		NotificationEntity studentNotice = created.get(0);
		NotificationEntity teacherNotice = created.get(1);

		assertEquals(7L, studentNotice.getRecipientId());
		assertEquals("student", studentNotice.getRole());
		assertEquals(NotificationType.CLASS_JOINED.name(), studentNotice.getType());
		assertEquals("You have joined Tiếng Anh 10", studentNotice.getMessage());
		assertEquals("/classes/101", studentNotice.getTargetUrl());
		assertEquals("CLASS_JOINED:7:101", studentNotice.getDedupeKey());

		assertEquals(10L, teacherNotice.getRecipientId());
		assertEquals("teacher", teacherNotice.getRole());
		assertEquals(NotificationType.STUDENT_JOINED_CLASS.name(), teacherNotice.getType());
		assertEquals("Hồ Văn Tiết has joined Tiếng Anh 10", teacherNotice.getMessage());
		assertEquals("/classes/101/students", teacherNotice.getTargetUrl());
		assertEquals("STUDENT_JOINED_CLASS:10:101:7", teacherNotice.getDedupeKey());
	}
}
