package com.wisefi.api.dashboard.dto.response;

import java.util.List;

public record ClassDetailResponse(
		ClassroomSummary classroom,
		List<AssignmentSummary> assignments
) {
}
