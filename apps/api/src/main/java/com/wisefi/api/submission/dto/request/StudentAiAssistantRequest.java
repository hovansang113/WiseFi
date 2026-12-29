package com.wisefi.api.submission.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentAiAssistantRequest(
		@NotBlank @Size(max = 120) String questionId,
		@Size(max = 600) String message
) {
}
