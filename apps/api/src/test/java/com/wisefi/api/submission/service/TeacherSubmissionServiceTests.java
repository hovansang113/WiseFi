package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.AssignmentHeaderRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.AssignmentOverviewRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.ClassroomRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.ProctorEventRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.StatusCountsRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.SubmissionRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TeacherSubmissionServiceTests {
	private TeacherSubmissionRepository repository;
	private AutomaticResultView automaticResultView;
	private TeacherSubmissionService service;

	@BeforeEach
	void setUp() {
		repository = mock(TeacherSubmissionRepository.class);
		automaticResultView = mock(AutomaticResultView.class);
		service = new TeacherSubmissionService(repository, automaticResultView);
	}

	@Test
	void overviewComputesKpisAssignmentsAndPreviewRows() {
		when(repository.findClassroomForTeacher(10L, 101L))
				.thenReturn(Optional.of(new ClassroomRow(101L, "ENG-10A · English 10A", 34)));
		when(repository.findAssignmentsOverview(10L, 101L)).thenReturn(List.of(
				new AssignmentOverviewRow(
						501L, "Unit 4 Exam", "exam", 1800,
						Instant.parse("2026-12-20T08:00:00Z"),
						18, 2, 2, 12, 3, 1, 2, 3),
				new AssignmentOverviewRow(
						502L, "Practice Present Simple", "practice", null,
						Instant.parse("2026-12-19T08:00:00Z"),
						12, 0, 0, 0, 8, 4, 0, 0)));
		when(repository.findSubmissions(501L, "all", PageRequest.of(0, 5))).thenReturn(List.of(
				new SubmissionRow(
						9001L, 7L, "Hồ Văn Tiết", "submitted",
						Instant.parse("2026-12-20T09:09:00Z"),
						Instant.parse("2026-12-20T09:30:00Z"),
						"pending_review", new BigDecimal("8.54"), null, null)));
		when(repository.findProctorEventsByAttemptIds(List.of(9001L))).thenReturn(List.of(
				new ProctorEventRow(1L, 9001L, "tab_hidden",
						Instant.parse("2026-12-20T09:05:00Z"), Instant.parse("2026-12-20T09:05:00Z")),
				new ProctorEventRow(2L, 9001L, "tab_visible",
						Instant.parse("2026-12-20T09:05:04Z"), Instant.parse("2026-12-20T09:05:04Z"))));

		var overview = service.getClassOverview(10L, 101L).orElseThrow();

		assertEquals("ENG-10A", overview.classroom().displayCode());
		assertEquals(1, overview.kpis().openExamCount());
		assertEquals(18, overview.kpis().activeExamSubmittedCount());
		assertEquals(5, overview.kpis().publishedSubmissionCount());
		assertEquals(2, overview.assignments().size());
		assertFalse(overview.assignments().get(0).canReleaseResults());
		assertTrue(overview.assignments().get(1).canReleaseResults());
		assertEquals("Rời tab 4 giây", overview.preview().rows().getFirst().proctorLabel());
		assertEquals(new BigDecimal("8.5"), overview.preview().rows().getFirst().aiDraftScore());
		assertNull(overview.preview().rows().getFirst().teacherScore());
	}

	@Test
	void canReleaseResultsAllowsPreviouslySentSubmissionsButBlocksPendingOrAiProcessing() {
		assertTrue(TeacherSubmissionService.canRelease(10, 0, 0, 10));
		assertTrue(TeacherSubmissionService.canRelease(10, 0, 0, 8));
		assertFalse(TeacherSubmissionService.canRelease(10, 0, 0, 0));
		assertFalse(TeacherSubmissionService.canRelease(10, 1, 0, 9));
		assertFalse(TeacherSubmissionService.canRelease(10, 0, 1, 9));
		assertFalse(TeacherSubmissionService.canRelease(0, 0, 0, 0));
	}

	@Test
	void invalidStatusFilterThrowsBadRequest() {
		var ex = assertThrows(ResponseStatusException.class,
				() -> service.getAssignmentSubmissions(10L, 101L, 501L, "unknown"));
		assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
	}

	@Test
	void proctorAlertHandlesTabLeavesShareStopLateAndNormal() {
		var normalRow = new SubmissionRow(
				1L, 1L, "A", "submitted",
				Instant.parse("2026-12-20T09:10:00Z"),
				Instant.parse("2026-12-20T09:30:00Z"),
				"approved", new BigDecimal("9.0"), new BigDecimal("9.0"), null);
		assertEquals("normal", TeacherSubmissionService.buildProctorAlert(normalRow, List.of()).level());
		assertEquals("Bình thường", TeacherSubmissionService.buildProctorAlert(normalRow, List.of()).label());

		var twoLeaves = List.of(
				new ProctorEventRow(1L, 1L, "tab_hidden",
						Instant.parse("2026-12-20T09:01:00Z"), Instant.parse("2026-12-20T09:01:00Z")),
				new ProctorEventRow(2L, 1L, "tab_visible",
						Instant.parse("2026-12-20T09:01:05Z"), Instant.parse("2026-12-20T09:01:05Z")),
				new ProctorEventRow(3L, 1L, "tab_hidden",
						Instant.parse("2026-12-20T09:02:00Z"), Instant.parse("2026-12-20T09:02:00Z")),
				new ProctorEventRow(4L, 1L, "tab_visible",
						Instant.parse("2026-12-20T09:02:06Z"), Instant.parse("2026-12-20T09:02:06Z")));
		var twoLeavesAlert = TeacherSubmissionService.buildProctorAlert(normalRow, twoLeaves);
		assertEquals("danger", twoLeavesAlert.level());
		assertEquals("Rời tab 2 lần (11s)", twoLeavesAlert.label());

		var shareStoppedAlert = TeacherSubmissionService.buildProctorAlert(normalRow, List.of(
				new ProctorEventRow(5L, 1L, "share_interrupted", null, Instant.parse("2026-12-20T09:03:00Z"))));
		assertEquals("danger", shareStoppedAlert.level());
		assertEquals("Mất chia sẻ màn hình", shareStoppedAlert.label());

		var lateRow = new SubmissionRow(
				2L, 2L, "B", "submitted",
				Instant.parse("2026-12-20T09:32:00Z"),
				Instant.parse("2026-12-20T09:30:00Z"),
				"ai_processing", null, null, null);
		var lateAlert = TeacherSubmissionService.buildProctorAlert(lateRow, List.of());
		assertEquals("warning", lateAlert.level());
		assertEquals("Nộp trễ 2 phút", lateAlert.label());

		var timedOutRow = new SubmissionRow(
				3L, 3L, "C", "timed_out",
				Instant.parse("2026-12-20T09:31:30Z"),
				Instant.parse("2026-12-20T09:30:00Z"),
				"ai_processing", null, null, null);
		assertEquals("normal", TeacherSubmissionService.buildProctorAlert(timedOutRow, List.of()).level());
	}

	@Test
	void assignmentSubmissionsSetsCanReleaseAndAllSentFlags() {
		when(repository.findClassroomForTeacher(10L, 101L))
				.thenReturn(Optional.of(new ClassroomRow(101L, "ENG-10A · English 10A", 10)));
		when(repository.findAssignmentForTeacher(10L, 101L, 501L))
				.thenReturn(Optional.of(new AssignmentHeaderRow(
						501L, "Unit 4 Exam", "exam", 1800, Instant.parse("2026-12-20T08:00:00Z"))));
		when(repository.countSubmissionsByStatus(501L))
				.thenReturn(new StatusCountsRow(4, 0, 0, 3, 1));
		when(repository.findSubmissions(501L, "all", Pageable.unpaged())).thenReturn(List.of());

		var response = service.getAssignmentSubmissions(10L, 101L, 501L, "all").orElseThrow();
		assertTrue(response.canReleaseResults());
		assertFalse(response.allSent());

		when(repository.countSubmissionsByStatus(501L))
				.thenReturn(new StatusCountsRow(4, 0, 0, 0, 4));
		var sentResponse = service.getAssignmentSubmissions(10L, 101L, 501L, "all").orElseThrow();
		assertFalse(sentResponse.canReleaseResults());
		assertTrue(sentResponse.allSent());
	}
}
