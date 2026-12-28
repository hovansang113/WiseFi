package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

import com.wisefi.api.grading.dto.AutomaticResult;

public record TeacherSubmissionResultResponse(long studentId, String studentName, String attemptStatus,
		Instant submittedAt, String gradingStatus, BigDecimal publishedScore, AutomaticResult automaticResult) {
}
