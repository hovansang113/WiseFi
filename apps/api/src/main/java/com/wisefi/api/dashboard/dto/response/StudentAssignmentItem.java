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
		Instant dueAt
) {
	public StudentAssignmentItem(long id, long classroomId, String classroomCode, String classroomName,
			String title, String mode, Integer durationSeconds, String status, Long attemptId,
			BigDecimal score, Instant assignedAt) {
		this(id, classroomId, classroomCode, classroomName, title, mode, durationSeconds, status,
				attemptId, score, assignedAt, null);
	}
}
