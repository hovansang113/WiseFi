package com.wisefi.api.exam.dto.request;

import com.wisefi.api.exam.dto.ExamContent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveExamDraftRequest(
		@NotNull @Valid ExamContent content,
		@Size(max = 2000) String prompt,
		@Size(max = 255) String sourceName) {
}
