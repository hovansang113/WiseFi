package com.wisefi.api.writing.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveWritingDraftRequest(
		@NotNull(message = "Draft content is required.")
		@Size(max = 100_000, message = "Draft content exceeds maximum length.")
		String content,
		Long expectedVersion
) {
}
