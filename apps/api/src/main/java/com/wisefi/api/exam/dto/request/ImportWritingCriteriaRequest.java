package com.wisefi.api.exam.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ImportWritingCriteriaRequest(
		@NotEmpty @Size(max = MAX_CRITERIA) List<@NotNull @Valid SaveWritingCriterionRequest> criteria) {
	public static final int MAX_CRITERIA = 100;
}
