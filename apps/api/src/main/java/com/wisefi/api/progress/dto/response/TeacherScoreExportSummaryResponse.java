package com.wisefi.api.progress.dto.response;

public record TeacherScoreExportSummaryResponse(
		long classId,
		String classCode,
		String className,
		Long assignmentId,
		String assignmentTitle,
		int approvedReleasedCount,
		int totalSubmittedCount
) {
}
