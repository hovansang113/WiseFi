package com.wisefi.api.dashboard.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.dashboard.repository.StudentDashboardRepository;
import com.wisefi.api.dashboard.repository.StudentDashboardRepository.StudentAssignmentRow;
import com.wisefi.api.dashboard.repository.StudentDashboardRepository.StudentClassroomRow;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StudentDashboardServiceTests {
	private UserRepository users;
	private StudentDashboardRepository repository;
	private StudentDashboardService service;

	@BeforeEach
	void setUp() {
		users = mock(UserRepository.class);
		repository = mock(StudentDashboardRepository.class);
		service = new StudentDashboardService(users, repository);
	}

	private static UserEntity user(long id, String role, String status) {
		var entity = new UserEntity("Ho Van Tiet", "tiet@student.wisefi.vn", "hash", role);
		ReflectionTestUtils.setField(entity, "id", id);
		ReflectionTestUtils.setField(entity, "status", status);
		return entity;
	}

	@Test
	void getClassDetailRejectsDisabledStudentAccount() {
		when(users.findById(7L)).thenReturn(Optional.of(user(7L, "student", "disabled")));

		var result = service.getClassDetail(7L, 100L);

		assertTrue(result.isEmpty());
		verifyNoInteractions(repository);
	}

	@Test
	void getClassDetailRejectsTeacherAccount() {
		when(users.findById(10L)).thenReturn(Optional.of(user(10L, "teacher", "active")));

		var result = service.getClassDetail(10L, 100L);

		assertTrue(result.isEmpty());
		verifyNoInteractions(repository);
	}

	@Test
	void resolveStatusHandlesAllKnownAndEdgeStateCombinations() {
		assertEquals("not_started", StudentDashboardService.resolveStatus(null, null));
		assertEquals("not_started", StudentDashboardService.resolveStatus("awaiting_permission", null));
		assertEquals("in_progress", StudentDashboardService.resolveStatus("in_progress", null));

		// Submitted & timed_out with non-ready grading statuses (including failed) stay submitted
		assertEquals("submitted", StudentDashboardService.resolveStatus("submitted", null));
		assertEquals("submitted", StudentDashboardService.resolveStatus("submitted", "queued"));
		assertEquals("submitted", StudentDashboardService.resolveStatus("submitted", "processing"));
		assertEquals("submitted", StudentDashboardService.resolveStatus("submitted", "failed"));
		assertEquals("submitted", StudentDashboardService.resolveStatus("timed_out", "queued"));

		// Ready grading status always resolves to results_available
		assertEquals("results_available", StudentDashboardService.resolveStatus("submitted", "ready"));
		assertEquals("results_available", StudentDashboardService.resolveStatus("timed_out", "ready"));
		assertEquals("results_available", StudentDashboardService.resolveStatus("in_progress", "ready"));

		// Unexpected non-null attempt status defaults safely to submitted (not not_started)
		assertEquals("submitted", StudentDashboardService.resolveStatus("unknown_future_status", null));
	}

	@Test
	void getClassDetailComputesPendingAndAverageScoreAcrossEdgeStatuses() {
		when(users.findById(7L)).thenReturn(Optional.of(user(7L, "student", "active")));
		StudentClassroomRow classRow = mock(StudentClassroomRow.class);
		when(classRow.getId()).thenReturn(100L);
		when(classRow.getRawName()).thenReturn("ENG-10A · Tiếng Anh 10");
		when(classRow.getTeacherName()).thenReturn("Dinh Thi Mung");
		when(repository.findEnrolledClassroom(7L, 100L)).thenReturn(Optional.of(classRow));

		StudentAssignmentRow failedRow = assignmentRow(1L, "submitted", "failed", null);
		StudentAssignmentRow timedOutReadyRow = assignmentRow(2L, "timed_out", "ready", new BigDecimal("8.500"));
		StudentAssignmentRow inProgressRow = assignmentRow(3L, "in_progress", null, null);
		when(repository.findAssignmentsForStudentInClass(7L, 100L))
				.thenReturn(List.of(failedRow, timedOutReadyRow, inProgressRow));

		var detail = service.getClassDetail(7L, 100L).orElseThrow();
		assertEquals(1, detail.classroom().pendingAssignments());
		assertEquals(new BigDecimal("8.5"), detail.classroom().averageScore());
		assertEquals("submitted", detail.assignments().get(0).status());
		assertEquals("results_available", detail.assignments().get(1).status());
		assertEquals("in_progress", detail.assignments().get(2).status());
	}

	private static StudentAssignmentRow assignmentRow(
			long id, String attemptStatus, String gradingStatus, BigDecimal score) {
		StudentAssignmentRow row = mock(StudentAssignmentRow.class);
		when(row.getId()).thenReturn(id);
		when(row.getClassroomId()).thenReturn(100L);
		when(row.getClassroomRawName()).thenReturn("ENG-10A · Tiếng Anh 10");
		when(row.getTitle()).thenReturn("Task " + id);
		when(row.getMode()).thenReturn("exam");
		when(row.getDurationSeconds()).thenReturn(1800);
		when(row.getAssignedAt()).thenReturn(Instant.parse("2026-12-10T08:00:00Z"));
		when(row.getAttemptStatus()).thenReturn(attemptStatus);
		when(row.getGradingStatus()).thenReturn(gradingStatus);
		when(row.getScore()).thenReturn(score);
		return row;
	}
}
