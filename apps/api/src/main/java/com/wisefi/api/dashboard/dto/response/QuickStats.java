package com.wisefi.api.dashboard.dto.response;

public record QuickStats(
		int activeClassCount,
		int totalStudentCount,
		int pendingReviewCount,
		int publishedAssignmentCount
) {
}
