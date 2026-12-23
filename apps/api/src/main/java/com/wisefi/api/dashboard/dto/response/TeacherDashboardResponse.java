package com.wisefi.api.dashboard.dto.response;

import java.util.List;

public record TeacherDashboardResponse(
		TeacherSummary teacher,
		QuickStats stats,
		List<RecentAssignment> recentAssignments,
		List<TeacherDashboardClassSummary> classes
) {
}
