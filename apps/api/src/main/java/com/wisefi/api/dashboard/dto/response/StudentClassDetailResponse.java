package com.wisefi.api.dashboard.dto.response;

import java.util.List;

public record StudentClassDetailResponse(
		StudentClassroomSummary classroom,
		List<StudentAssignmentItem> assignments
) {
}
