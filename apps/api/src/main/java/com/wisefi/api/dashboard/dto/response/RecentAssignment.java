package com.wisefi.api.dashboard.dto.response;

import java.time.Instant;

public record RecentAssignment(
		long id,
		long classroomId,
		String classroomDisplayCode,
		String title,
		String mode,
		int submittedCount,
		int studentCount,
		int pendingReviewCount,
		int readyCount,
		String status,
		Instant assignedAt
) {
}
