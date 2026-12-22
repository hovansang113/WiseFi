package com.wisefi.api.auth.dto.request;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@NotBlank @Email @Size(max = 254) String email,
		@NotBlank @Size(max = 128) String password,
		@Pattern(regexp = "teacher|student") String portal
) {
	public LoginRequest {
		if (email != null) {
			email = email.strip().toLowerCase(Locale.ROOT);
		}
	}

	@Override
	public String toString() {
		return "LoginRequest";
	}
}
