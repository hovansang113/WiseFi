package com.wisefi.api.proctor.service;

import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.proctor.entity.ProctorEvidenceEntity;
import com.wisefi.api.proctor.entity.ProctorEventEntity;
import com.wisefi.api.proctor.repository.ProctorEvidenceAccessAuditRepository;
import com.wisefi.api.proctor.repository.ProctorEvidenceRepository;
import com.wisefi.api.proctor.repository.ProctorEventRepository;
import com.wisefi.api.proctor.repository.TeacherProctorReviewRepository;
import com.wisefi.api.proctor.dto.TeacherProctorStudentStatusRow;
import com.wisefi.api.proctor.dto.TeacherProctorEventCountRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TeacherProctorReviewServiceTests {
	private AssignmentRepository assignments;
	private TeacherProctorReviewRepository timeline;
	private AttemptRepository attempts;
	private ProctorEventRepository events;
	private ProctorEvidenceRepository evidence;
	private ProctorEvidenceAccessAuditRepository audits;
	private CloudinaryEvidenceStorage storage;
	private TeacherProctorReviewService service;

	@BeforeEach
	void setUp() {
		assignments = mock(AssignmentRepository.class);
		timeline = mock(TeacherProctorReviewRepository.class);
		attempts = mock(AttemptRepository.class);
		events = mock(ProctorEventRepository.class);
		evidence = mock(ProctorEvidenceRepository.class);
		audits = mock(ProctorEvidenceAccessAuditRepository.class);
		storage = mock(CloudinaryEvidenceStorage.class);
		service = new TeacherProctorReviewService(true, assignments, timeline, attempts, events,
				evidence, audits, storage, new ObjectMapper());
	}

	@Test
	void summarizesEventAndEvidenceCountsForTheSelectedStudent() {
		var tabCounts = mock(TeacherProctorEventCountRow.class);
		var imageCounts = mock(TeacherProctorEventCountRow.class);
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(tabCounts.getEventType()).thenReturn("tab_hidden");
		when(tabCounts.getEventCount()).thenReturn(4L);
		when(tabCounts.getEvidenceCount()).thenReturn(0L);
		when(imageCounts.getEventType()).thenReturn("multiple_faces");
		when(imageCounts.getEventCount()).thenReturn(2L);
		when(imageCounts.getEvidenceCount()).thenReturn(5L);
		when(timeline.countEventsByType(41L, 7L, 82L)).thenReturn(List.of(tabCounts, imageCounts));

		var summary = service.getEventSummary(7L, 41L, 82L);

		assertEquals(6L, summary.totalEventCount());
		assertEquals(5L, summary.totalEvidenceCount());
		assertEquals(2, summary.eventCounts().size());
	}

	@Test
	void returnsRosterStatusesIncludingStudentsWithoutAttempts() {
		var row = mock(TeacherProctorStudentStatusRow.class);
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(row.getStudentId()).thenReturn(91L);
		when(row.getStudentName()).thenReturn("Student Without Attempt");
		when(row.getAttemptId()).thenReturn(null);
		when(row.getAttemptStatus()).thenReturn(null);
		when(row.getCameraStatus()).thenReturn("not_required");
		when(row.getAnomalyCount()).thenReturn(0L);
		when(timeline.findStudentStatuses(41L, 7L)).thenReturn(List.of(row));

		var statuses = service.getStudentStatuses(7L, 41L);

		assertThat(statuses).hasSize(1);
		assertThat(statuses.getFirst().studentId()).isEqualTo(91L);
		assertThat(statuses.getFirst().attemptId()).isNull();
		assertThat(statuses.getFirst().cameraStatus()).isEqualTo("not_required");
		assertThat(statuses.getFirst().anomalyCount()).isZero();
	}

	@Test
	void appliesEventAndTimeFiltersWithStableReceivedOrderAndPagination() {
		var pageable = PageRequest.of(0, 25, org.springframework.data.domain.Sort.by(
				org.springframework.data.domain.Sort.Order.desc("receivedAt"),
				org.springframework.data.domain.Sort.Order.desc("id")));
		var row = new com.wisefi.api.proctor.dto.ProctorTimelineRow(12L, 82L, "A Student",
				"multiple_faces", Instant.parse("2026-12-27T03:00:00Z"), Instant.parse("2026-12-27T03:00:01Z"),
				null, "{\"faceCount\":2.0}", 1L);
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(timeline.findTimeline(eq(41L), eq(7L), isNull(), eq("multiple_faces"), eq(false), any(), any(), any()))
				.thenReturn(new PageImpl<>(List.of(row), pageable, 1));

		var page = service.getTimeline(7L, 41L, 0, 25, "multiple_faces", null, false,
				Instant.parse("2026-12-27T02:00:00Z"), Instant.parse("2026-12-27T04:00:00Z"));

		assertThat(page.getContent()).hasSize(1);
		assertEquals(12L, page.getContent().getFirst().id());
		assertEquals(82L, page.getContent().getFirst().attemptId());
		assertEquals(1L, page.getContent().getFirst().evidenceCount());
		verify(timeline).findTimeline(eq(41L), eq(7L), isNull(), eq("multiple_faces"), eq(false),
			eq(Instant.parse("2026-12-27T02:00:00Z")), eq(Instant.parse("2026-12-27T04:00:00Z")), any());
	}

	@Test
	void hidesAssignmentFromUnrelatedTeacher() {
		when(assignments.existsOwnedByTeacher(41L, 99L)).thenReturn(false);

		var error = assertThrows(ResponseStatusException.class,
				() -> service.getTimeline(99L, 41L, 0, 25, null, null, false, null, null));

		assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
		verifyNoInteractions(timeline);
	}

	@Test
	void rejectsInvalidEventTypeAndTimeRangeBeforeQueryingTimeline() {
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);

		var invalidType = assertThrows(ResponseStatusException.class,
				() -> service.getTimeline(7L, 41L, 0, 25, "not-an-event", null, false, null, null));
		assertEquals(HttpStatus.BAD_REQUEST, invalidType.getStatusCode());

		var tooWide = assertThrows(ResponseStatusException.class,
				() -> service.getTimeline(7L, 41L, 0, 25, null, null, false,
						Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-02T00:00:01Z")));
		assertEquals(HttpStatus.BAD_REQUEST, tooWide.getStatusCode());
		verifyNoInteractions(timeline);
	}

	@Test
	void neverReturnsEvidenceFromAnotherAssignment() {
		var attempt = AttemptEntity.start(999L, 21L, 7L, Instant.now(), 3600);
		ReflectionTestUtils.setField(attempt, "id", 82L);
		var event = new ProctorEventEntity(82L, "multiple_faces", "event", Instant.now(), Instant.now(), null, null);
		ReflectionTestUtils.setField(event, "id", 12L);
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(events.findById(12L)).thenReturn(Optional.of(event));
		when(attempts.findById(82L)).thenReturn(Optional.of(attempt));

		var error = assertThrows(ResponseStatusException.class, () -> service.getEvidence(7L, 41L, 12L));

		assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
		verify(evidence, never()).findAllByEventIdOrderByEvidenceNo(12L);
	}

	@Test
	void signsAuthenticatedEvidenceForFiveMinutesAndWritesAudit() throws Exception {
		var attempt = AttemptEntity.start(41L, 21L, 7L, Instant.now(), 3600);
		ReflectionTestUtils.setField(attempt, "id", 82L);
		var event = new ProctorEventEntity(82L, "multiple_faces", "event", Instant.now(), Instant.now(), null, null);
		ReflectionTestUtils.setField(event, "id", 12L);
		var item = new ProctorEvidenceEntity(12L, 82L, 1, "private-id", "jpg", 1234, 640, 480, "hash", Instant.now());
		ReflectionTestUtils.setField(item, "id", 15L);
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(events.findById(12L)).thenReturn(Optional.of(event));
		when(attempts.findById(82L)).thenReturn(Optional.of(attempt));
		when(evidence.findByIdAndEventId(15L, 12L)).thenReturn(Optional.of(item));
		when(storage.isConfigured()).thenReturn(true);
		when(storage.privateDownloadUrl(eq("private-id"), eq("jpg"), any())).thenReturn("https://signed.test/short-lived");

		var access = service.getEvidenceAccess(7L, 41L, 12L, 15L);

		assertThat(access.available()).isTrue();
		assertThat(access.url()).isEqualTo("https://signed.test/short-lived");
		assertThat(Duration.between(Instant.now(), access.expiresAt()).toSeconds()).isBetween(295L, 300L);
		verify(audits).save(any());
	}

	@Test
	void auditsCloudinaryMissingAndDoesNotIssueUrl() throws Exception {
		var attempt = AttemptEntity.start(41L, 21L, 7L, Instant.now(), 3600);
		ReflectionTestUtils.setField(attempt, "id", 82L);
		var event = new ProctorEventEntity(82L, "multiple_faces", "event", Instant.now(), Instant.now(), null, null);
		ReflectionTestUtils.setField(event, "id", 12L);
		var item = new ProctorEvidenceEntity(12L, 82L, 1, "private-id", "jpg", 1234, 640, 480, "hash", Instant.now());
		ReflectionTestUtils.setField(item, "id", 15L);
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(events.findById(12L)).thenReturn(Optional.of(event));
		when(attempts.findById(82L)).thenReturn(Optional.of(attempt));
		when(evidence.findByIdAndEventId(15L, 12L)).thenReturn(Optional.of(item));
		when(storage.isConfigured()).thenReturn(false);

		var result = service.getEvidenceAccess(7L, 41L, 12L, 15L);

		assertThat(result.available()).isFalse();
		assertThat(result.url()).isNull();
		verify(audits).save(any());
		verify(storage, never()).privateDownloadUrl(any(), any(), any());
	}

	@Test
	void auditsDeniedEvidenceLookupWithinOwnedAssignment() {
		when(assignments.existsOwnedByTeacher(41L, 7L)).thenReturn(true);
		when(events.findById(404L)).thenReturn(Optional.empty());

		var error = assertThrows(ResponseStatusException.class,
				() -> service.getEvidenceAccess(7L, 41L, 404L, 909L));

		assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
		verify(audits).save(org.mockito.ArgumentMatchers.argThat(audit ->
				"denied".equals(org.springframework.test.util.ReflectionTestUtils.getField(audit, "outcome"))));
	}
}
