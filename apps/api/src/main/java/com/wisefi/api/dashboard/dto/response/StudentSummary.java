package com.wisefi.api.dashboard.dto.response;

public record StudentSummary(
		long id,
		String fullName,
		String email,
		String initials
) {
}
