package com.wisefi.api.dashboard.dto.response;

import java.math.BigDecimal;

public record DashboardClassroomSummary(
		long id,
		String displayCode,
		String name,
		int studentCount,
		int pendingReviewCount,
		int activeExamCount,
		BigDecimal averageScore,
		int gradedAssignmentCount,
		boolean archived
) {
}
