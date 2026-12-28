package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wisefi.api.grading.dto.AutomaticResult;

public record StudentSubmissionStatusResponse(
		long assignmentId,
		long classroomId,
		String classroomCode,
		String classroomName,
		String teacherName,
		String title,
		String mode,
		Long attemptId,
		String submissionState,
		String headlineStatus,
		String reviewStatusMessage,
		boolean autoSubmitted,
		boolean teacherApproved,
		Instant submittedAt,
		Instant cutoffAt,
		Instant gradedAt,
		BigDecimal publishedScore,
		Integer correctCount,
		Integer incorrectCount,
		Integer blankCount,
		Map<String, Object> publishedItemResults,
		List<Map<String, Object>> publishedTopicAnalysis,
		AutomaticResult automaticResult,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> correctAnswers
) {
}
