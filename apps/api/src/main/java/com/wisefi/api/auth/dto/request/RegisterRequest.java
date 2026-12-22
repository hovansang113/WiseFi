package com.wisefi.api.auth.dto.request;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Size(max = 200) String fullName,
		@NotBlank @Email @Size(max = 254) String email,
		@NotBlank @Size(min = 15, max = 128) String password
) {
	public RegisterRequest {
		if (fullName != null) {
			fullName = fullName.strip();
		}
		if (email != null) {
			email = email.strip().toLowerCase(Locale.ROOT);
		}
	}

	@Override
	public String toString() {
		return "RegisterRequest";
	}
}
