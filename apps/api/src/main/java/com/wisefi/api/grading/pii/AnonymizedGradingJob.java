package com.wisefi.api.grading.pii;

import java.time.Instant;
import java.util.Map;

public record AnonymizedGradingJob(
		String correlationId,
		long assignmentId,
		String rubricCode,
		String studentIdToken,
		String studentNameToken,
		String studentEmailToken,
		Map<String, String> sanitizedAnswers,
		Instant createdAt
) {
}
