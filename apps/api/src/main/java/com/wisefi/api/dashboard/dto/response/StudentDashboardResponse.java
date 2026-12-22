package com.wisefi.api.dashboard.dto.response;

import java.util.List;

public record StudentDashboardResponse(
		StudentSummary student,
		List<StudentClassroomSummary> classes,
		List<StudentAssignmentItem> recentAssignments
) {
}
