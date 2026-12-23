package com.wisefi.api.writing.dto.response;

public record WritingAssignmentContext(
		long id,
		long classroomId,
		String classroomCode,
		String classroomName,
		String title,
		String mode,
		Integer durationSeconds,
		boolean editable
) {
}
