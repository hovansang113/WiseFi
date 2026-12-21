package com.wisefi.api.dashboard.dto;

import java.util.List;

public record TeacherDashboardResponse(
		TeacherSummary teacher,
		QuickStats stats,
		List<RecentAssignment> recentAssignments,
		List<ClassroomSummary> classes
) {
}
