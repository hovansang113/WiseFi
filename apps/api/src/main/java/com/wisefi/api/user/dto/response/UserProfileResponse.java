package com.wisefi.api.user.dto.response;

public record UserProfileResponse(
		long id,
		String fullName,
		String email,
		String role
) {
}
