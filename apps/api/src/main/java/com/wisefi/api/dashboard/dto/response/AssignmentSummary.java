package com.wisefi.api.dashboard.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record AssignmentSummary(
		long id,
		long classroomId,
		String title,
		String mode,
		Integer durationSeconds,
		int submittedCount,
		int studentCount,
		int pendingReviewCount,
		int readyCount,
		int proctorWarningCount,
		int tabLeaveCount,
		BigDecimal averageScore,
		String status,
		Instant assignedAt,
		boolean monitorTab,
		boolean monitorCamera,
		boolean monitorFullscreen,
		boolean active,
		long startedAttemptCount
) {
}
