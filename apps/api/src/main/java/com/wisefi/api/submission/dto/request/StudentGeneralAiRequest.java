package com.wisefi.api.submission.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentGeneralAiRequest(
		@NotBlank @Size(max = 600) String message,
		@Size(max = 6) List<@Valid Turn> history
) {
	public record Turn(
			@NotBlank @Size(max = 16) String role,
			@NotBlank @Size(max = 1500) String content
	) {
	}
}
