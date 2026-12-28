package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.wisefi.api.grading.dto.AutomaticResult;

public record TeacherExamReviewResponse(String reviewStatus, BigDecimal aiDraftScore, BigDecimal teacherScore,
		AutomaticResult automaticResult, List<Answer> answers, List<String> writingCriteria) {
	public record Answer(String prompt, String answer, String expectedAnswer, String status) {
	}
}
