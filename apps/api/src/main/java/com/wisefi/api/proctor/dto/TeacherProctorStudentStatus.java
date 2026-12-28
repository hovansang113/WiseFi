package com.wisefi.api.proctor.dto;

import java.time.Instant;

public record TeacherProctorStudentStatus(
		long studentId,
		String studentName,
		Long attemptId,
		String attemptStatus,
		String cameraStatus,
		long anomalyCount,
		Instant latestEventAt) {
}
