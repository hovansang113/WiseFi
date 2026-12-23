package com.wisefi.api.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
		@NotBlank @Size(max = 200) String fullName
) {
	public UpdateProfileRequest {
		if (fullName != null) {
			fullName = fullName.strip();
		}
	}
}
