package com.wisefi.api.dashboard.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record StudentAssignmentItem(
		long id,
		long classroomId,
		String classroomCode,
		String classroomName,
		String title,
		String mode,
		Integer durationSeconds,
		String status,
		Long attemptId,
		BigDecimal score,
		Instant assignedAt,
		Instant dueAt,
		boolean monitorTab,
		boolean recordingRequired,
		boolean monitorCamera,
		boolean monitorFullscreen
) {
	public StudentAssignmentItem(long id, long classroomId, String classroomCode, String classroomName,
			String title, String mode, Integer durationSeconds, String status, Long attemptId,
			BigDecimal score, Instant assignedAt) {
		this(id, classroomId, classroomCode, classroomName, title, mode, durationSeconds, status,
				attemptId, score, assignedAt, null, false, false, false, false);
	}

	public StudentAssignmentItem(long id, long classroomId, String classroomCode, String classroomName,
			String title, String mode, Integer durationSeconds, String status, Long attemptId,
			BigDecimal score, Instant assignedAt, Instant dueAt) {
		this(id, classroomId, classroomCode, classroomName, title, mode, durationSeconds, status,
				attemptId, score, assignedAt, dueAt, false, false, false, false);
	}
}
