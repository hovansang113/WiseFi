package com.wisefi.api.assignment.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssignExamRequest(
		@NotEmpty @Size(max = 100) List<@NotNull @Min(1) Long> classroomIds,
		@NotNull Mode mode,
		@Min(1) @Max(600) Integer durationMinutes,
		Boolean monitorTab,
		Boolean recordingRequired,
		Boolean monitorCamera,
		Boolean monitorFullscreen,
		Instant dueAt,
		@NotNull Rubric rubric) {

	public enum Mode {
		EXAM, PRACTICE
	}

	public enum Rubric {
		GENERAL, KNOWLEDGE, SKILLS
	}
}
