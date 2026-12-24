package com.wisefi.api.grading.pii;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record AiDraftGradingResult(
		String correlationId,
		String studentIdToken,
		BigDecimal draftScore,
		String overallFeedback,
		Map<String, String> itemFeedbacks,
		Instant generatedAt
) {
}
