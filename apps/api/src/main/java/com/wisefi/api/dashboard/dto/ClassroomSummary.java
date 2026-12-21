package com.wisefi.api.dashboard.dto;

import java.math.BigDecimal;

public record ClassroomSummary(
		long id,
		String code,
		String name,
		int studentCount,
		int pendingReviewCount,
		int activeExamCount,
		BigDecimal averageScore,
		int publishedCount,
		boolean archived
) {
}
