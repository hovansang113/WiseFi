package com.wisefi.api.exam.dto.request;

import java.util.List;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.ExamLayout;
import com.wisefi.api.exam.dto.ExamLayout.Format;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GenerateExamRequest(
		@Size(max = 2000) String prompt,
		@NotNull Level level,
		Focus focus,
		@Min(1) @Max(ExamContent.EXAM_QUESTION_COUNT) Integer questionCount,
		Format format,
		@Valid TemplateOptions templateOptions) {
	public GenerateExamRequest(String prompt, Level level, Focus focus, Integer questionCount) {
		this(prompt, level, focus, questionCount, null, null);
	}

	public enum Level { A1, A2, B1, B2, C1, C2 }

	public enum Focus { GRAMMAR, VOCABULARY, READING, MIXED }

	public record TemplateOptions(
			@Size(max = 120) String centerName,
			@Size(max = 100) String className,
			@Size(max = 40) String examCode,
			@Min(1) @Max(300) Integer durationMinutes,
			@Min(30) @Max(300) Integer essayWordCount,
			@Size(max = ExamLayout.MAX_WRITING_CRITERIA)
			List<@NotBlank @Size(max = ExamLayout.MAX_CRITERION_LENGTH) String> writingCriteria) {
		public ExamLayout.Header header(Level level, Format format) {
			return new ExamLayout.Header(centerName, className, format == Format.EXAM ? examCode : null, level,
					format == Format.EXAM ? Integer.valueOf(60) : durationMinutes);
		}
	}
}
