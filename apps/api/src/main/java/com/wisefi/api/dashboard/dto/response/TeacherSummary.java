package com.wisefi.api.dashboard.dto.response;

public record TeacherSummary(
		long id,
		String fullName,
		String email,
		String initials
) {
}
