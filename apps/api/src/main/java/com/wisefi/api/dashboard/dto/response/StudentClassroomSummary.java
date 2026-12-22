package com.wisefi.api.dashboard.dto.response;

import java.math.BigDecimal;

public record StudentClassroomSummary(
		long id,
		String code,
		String name,
		String teacherName,
		int totalAssignments,
		int pendingAssignments,
		BigDecimal averageScore,
		boolean hasNewActivity
) {
}
