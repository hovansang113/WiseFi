package com.wisefi.api.proctor.dto;

import java.time.Instant;
import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProctorEventRequest(
		@NotBlank @Size(max = 64) String clientEventId,
		@NotBlank @Size(max = 32) String eventType,
		@NotNull Instant observedAt,
		@Min(0) @Max(86_400_000) Long durationMs,
		@Size(max = 8) Map<String, Double> signal) {
}
