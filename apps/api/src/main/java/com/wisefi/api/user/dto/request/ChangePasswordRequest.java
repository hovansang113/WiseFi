package com.wisefi.api.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
		@NotBlank String currentPassword,
		@NotBlank @Size(min = 15, max = 128) String newPassword,
		@NotBlank String confirmPassword
) {
	@Override
	public String toString() {
		return "ChangePasswordRequest";
	}
}
