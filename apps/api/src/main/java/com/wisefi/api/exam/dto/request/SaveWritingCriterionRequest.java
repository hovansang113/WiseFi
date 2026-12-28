package com.wisefi.api.exam.dto.request;

import com.wisefi.api.exam.dto.ExamLayout;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveWritingCriterionRequest(
		@NotBlank @Size(max = ExamLayout.MAX_CRITERION_LENGTH) String description) {
	public SaveWritingCriterionRequest {
		if (description != null) {
			description = description.strip();
		}
	}
}
