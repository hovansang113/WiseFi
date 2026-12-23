package com.wisefi.api.dashboard.dto.response;

import java.math.BigDecimal;

public record TeacherDashboardClassSummary(
		long id,
		String displayCode,
		String name,
		int pendingReviewCount,
		int activeExamCount,
		BigDecimal averageScore,
		int gradedAssignmentCount,
		boolean archived
) {
}
