package com.wisefi.api.dashboard.dto;

import java.util.List;

public record ClassDetailResponse(
		ClassroomSummary classroom,
		List<AssignmentSummary> assignments
) {
}
