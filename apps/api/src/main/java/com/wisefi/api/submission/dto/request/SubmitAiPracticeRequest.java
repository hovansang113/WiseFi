package com.wisefi.api.submission.dto.request;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitAiPracticeRequest(
		@NotNull @Size(min = 1, max = 30) Map<@NotBlank String, @Size(max = 1500) String> answers
) {
}
