package com.wisefi.api.proctor.service;

import java.time.Instant;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.proctor.repository.ProctorEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProctorEventServiceTests {
	private AttemptRepository attempts;
	private AssignmentRepository assignments;
	private ProctorEventRepository events;
	private JdbcTemplate jdbc;
	private ProctorEventService service;

	@BeforeEach
	void setUp() {
		attempts = mock(AttemptRepository.class);
		assignments = mock(AssignmentRepository.class);
		events = mock(ProctorEventRepository.class);
		jdbc = mock(JdbcTemplate.class);
		service = new ProctorEventService(attempts, assignments, events, jdbc, mock(ObjectMapper.class));
	}

	@Test
	void rejectsEventsForAnotherStudentsAttemptWithoutReadingAssignment() {
		var attempt = AttemptEntity.start(501L, 21L, 7L, Instant.now(), 3_600);
		ReflectionTestUtils.setField(attempt, "id", 801L);
		when(attempts.findByIdWithLock(801L)).thenReturn(Optional.of(attempt));

		var error = assertThrows(ResponseStatusException.class,
				() -> service.record(8L, 801L, event("camera_interrupted")));

		assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
		verify(assignments, never()).findById(501L);
		verifyNoInteractions(jdbc);
	}

	@Test
	void rejectsEventsWhenAttemptIsNotInProgress() {
		var attempt = AttemptEntity.start(501L, 21L, 7L, Instant.now(), 3_600);
		ReflectionTestUtils.setField(attempt, "id", 801L);
		attempt.finalizeAttempt("submitted", Instant.now(), 0);
		when(attempts.findByIdWithLock(801L)).thenReturn(Optional.of(attempt));

		var error = assertThrows(ResponseStatusException.class,
				() -> service.record(7L, 801L, event("camera_interrupted")));

		assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
		verify(assignments, never()).findById(501L);
	}

	@Test
	void monitoringEventsFollowTeacherAssignmentSettings() {
		var assignment = new AssignmentEntity(21L, 901L, 11L, "exam", 3_600,
				false, false, false, true, null, "general");
		assertFalse(ProctorEventService.enabled(assignment, ProctorEventService.MonitorKind.CAMERA));
		assertTrue(ProctorEventService.enabled(assignment, ProctorEventService.MonitorKind.FULLSCREEN));
		assertFalse(ProctorEventService.enabled(assignment, ProctorEventService.MonitorKind.TAB));
	}

	@Test
	void rateLimitsUniqueEventsPerActiveAttempt() {
		var attempt = AttemptEntity.start(501L, 21L, 7L, Instant.now(), 3_600);
		ReflectionTestUtils.setField(attempt, "id", 801L);
		var assignment = new AssignmentEntity(21L, 901L, 11L, "exam", 3_600,
				false, false, true, true, null, "general");
		when(attempts.findByIdWithLock(801L)).thenReturn(Optional.of(attempt));
		when(assignments.findById(501L)).thenReturn(Optional.of(assignment));
		when(events.findByAttemptIdAndClientEventId(801L, "client-event-1")).thenReturn(Optional.empty());
		when(events.countByAttemptIdAndReceivedAtAfter(org.mockito.ArgumentMatchers.eq(801L),
				org.mockito.ArgumentMatchers.any(Instant.class))).thenReturn(240L);

		var error = assertThrows(ResponseStatusException.class,
				() -> service.record(7L, 801L, event("camera_interrupted")));

		assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatusCode());
		verifyNoInteractions(jdbc);
	}

	private static com.wisefi.api.proctor.dto.ProctorEventRequest event(String eventType) {
		return new com.wisefi.api.proctor.dto.ProctorEventRequest(
				"client-event-1", eventType, Instant.now(), null, null);
	}
}
