package com.wisefi.api.proctor.dto;

import java.time.Instant;

public record ProctorEventResponse(
		long id,
		String clientEventId,
		String eventType,
		Instant observedAt,
		Instant receivedAt,
		Long durationMs) {
}
