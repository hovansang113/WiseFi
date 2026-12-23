package com.wisefi.api.exam.dto.request;

import com.wisefi.api.exam.dto.ExamContent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GenerateExamRequest(
		@Size(max = 2000) String prompt,
		@NotNull Level level,
		@NotNull Focus focus,
		@NotNull @Min(1) @Max(ExamContent.MAX_QUESTIONS) Integer questionCount) {
	public enum Level { A1, A2, B1, B2, C1, C2 }

	public enum Focus { GRAMMAR, VOCABULARY, READING, MIXED }
}
