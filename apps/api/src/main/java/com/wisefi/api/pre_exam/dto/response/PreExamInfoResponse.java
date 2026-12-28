package com.wisefi.api.pre_exam.dto.response;

import java.time.Instant;

public record PreExamInfoResponse(
		long assignmentId,
		long classroomId,
		String classroomCode,
		String classroomName,
		String teacherName,
		String title,
		String mode,
		String status,
		Integer durationSeconds,
		Instant assignedAt,
		Instant scheduledStartAt,
		Instant dueAt,
		Instant serverTime,
		boolean lockedBeforeStart,
		Integer wordCountMin,
		Integer wordCountMax,
		boolean monitorTab,
		boolean cameraRequired,
		boolean monitorFullscreen,
		Long attemptId
) {
}
