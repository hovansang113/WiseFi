package com.wisefi.api.grading.pii;

import java.util.Map;

public record GradingSubmissionInput(
		long attemptId,
		long assignmentId,
		Long studentId,
		String studentFullName,
		String studentEmail,
		String rubricCode,
		Map<String, String> answers
) {
}
