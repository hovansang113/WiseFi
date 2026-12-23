package com.wisefi.api.dashboard.dto.response;

import java.util.List;

public record ClassDetailResponse(
		DashboardClassroomSummary classroom,
		List<AssignmentSummary> assignments,
		ClassroomInfo classInfo,
		List<ClassroomStudent> students
) {
}
