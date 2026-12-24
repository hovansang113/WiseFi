package com.wisefi.api.writing.dto.request;

import java.util.Map;

import jakarta.validation.constraints.Min;

public record PauseAttemptRequest(
		@Min(value = 0, message = "Remaining seconds cannot be negative.")
		Integer remainingSeconds,
		Map<String, String> answers
) {
}
