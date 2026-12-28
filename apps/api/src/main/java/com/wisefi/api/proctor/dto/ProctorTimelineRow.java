package com.wisefi.api.proctor.dto;

import java.time.Instant;

public record ProctorTimelineRow(
		long id,
		long attemptId,
		String studentName,
		String eventType,
		Instant observedAt,
		Instant receivedAt,
		Long durationMs,
		String signalData,
		long evidenceCount) {
}
