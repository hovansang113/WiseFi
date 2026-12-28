package com.wisefi.api.proctor.dto;

import java.time.Instant;
import java.util.Map;

public record ProctorTimelineItem(
		long id,
		long attemptId,
		String studentName,
		String eventType,
		Instant observedAt,
		Instant receivedAt,
		Long durationMs,
		Map<String, Double> signal,
		long evidenceCount) {
}
