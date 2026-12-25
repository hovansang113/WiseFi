package com.wisefi.api.writing.dto.request;

import java.util.Map;

import jakarta.validation.constraints.Min;

public record SubmitAttemptRequest(
		Map<String, String> answers,
		String content,
		boolean timedOut,
		@Min(value = 0, message = "Remaining seconds cannot be negative.")
		Integer remainingSeconds
) {
	public SubmitAttemptRequest(Map<String, String> answers, boolean timedOut, Integer remainingSeconds) {
		this(answers, null, timedOut, remainingSeconds);
	}
}
