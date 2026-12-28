package com.wisefi.api.proctor.service;

import java.time.Instant;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.proctor.entity.ProctorEventEntity;
import com.wisefi.api.proctor.repository.ProctorEvidenceRepository;
import com.wisefi.api.proctor.repository.ProctorEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProctorEvidenceServiceTests {
	private AttemptRepository attempts;
	private ProctorEventRepository events;
	private ProctorEvidenceRepository evidence;
	private CloudinaryEvidenceStorage storage;
	private ProctorEvidenceService service;

	@BeforeEach
	void setUp() {
		attempts = mock(AttemptRepository.class);
		events = mock(ProctorEventRepository.class);
		evidence = mock(ProctorEvidenceRepository.class);
		storage = mock(CloudinaryEvidenceStorage.class);
		service = new ProctorEvidenceService(attempts, events, evidence, storage);
	}

	@Test
	void reportsCloudinaryUnavailableWithoutUploadingWhenCredentialsAreMissing() throws Exception {
		var attempt = AttemptEntity.start(501L, 21L, 7L, Instant.now(), 3_600);
		ReflectionTestUtils.setField(attempt, "id", 801L);
		var event = new ProctorEventEntity(801L, "multiple_faces", "event-id", Instant.now(), Instant.now(), null, null);
		ReflectionTestUtils.setField(event, "id", 901L);
		when(attempts.findById(801L)).thenReturn(Optional.of(attempt));
		when(events.findMultipleFacesForUpdate(901L, 801L)).thenReturn(Optional.of(event));
		when(storage.isConfigured()).thenReturn(false);

		var error = assertThrows(ResponseStatusException.class,
				() -> service.upload(7L, 801L, 901L, null));

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
		verify(storage, never()).upload(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
		verify(evidence, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
	}
}
