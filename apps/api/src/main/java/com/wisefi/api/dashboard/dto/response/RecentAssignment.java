package com.wisefi.api.dashboard.dto.response;

import java.time.Instant;

public record RecentAssignment(
		long id,
		long classroomId,
		String classroomCode,
		String title,
		String mode,
		int submittedCount,
		int studentCount,
		int pendingReviewCount,
		String status,
		Instant assignedAt
) {
}
