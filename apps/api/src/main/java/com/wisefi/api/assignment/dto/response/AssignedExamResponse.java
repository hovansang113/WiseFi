package com.wisefi.api.assignment.dto.response;

import java.time.Instant;

public record AssignedExamResponse(
		long id,
		long classroomId,
		long examVersionId,
		String title,
		String mode,
		Integer durationSeconds,
		boolean monitorTab,
		boolean recordingRequired,
		boolean monitorCamera,
		boolean monitorFullscreen,
		Instant dueAt,
	String rubric) {
}
