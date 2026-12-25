package com.wisefi.api.grading.pii;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record TeacherGradingDraftView(
		long attemptId,
		long assignmentId,
		long studentId,
		String studentFullName,
		String studentEmail,
		BigDecimal draftScore,
		String overallFeedback,
		Map<String, String> itemFeedbacks,
		Instant generatedAt
) {
}
