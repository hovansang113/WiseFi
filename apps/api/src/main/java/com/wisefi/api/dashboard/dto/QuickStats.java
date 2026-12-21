package com.wisefi.api.dashboard.dto;

public record QuickStats(
		int activeClassCount,
		int totalStudentCount,
		int pendingReviewCount,
		int publishedAssignmentCount
) {
}
