package com.wisefi.api.exam.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wisefi.api.exam.dto.request.GenerateExamRequest.Level;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ExamLayout(
		@NotNull Format format, @NotNull @Valid Header header, BigDecimal totalPoints,
		@Size(max = 6) List<@NotBlank @Size(max = 400) String> learningObjectives,
		@Size(max = 15) List<@NotNull @Valid Vocabulary> vocabulary,
		@Valid Grammar grammar,
		@NotNull @Size(min = 3, max = 8) List<@NotNull @Valid Section> sections,
		@Size(max = MAX_WRITING_CRITERIA) List<@NotBlank @Size(max = MAX_CRITERION_LENGTH) String> writingCriteria) {
	public static final int MAX_WRITING_CRITERIA = 8;
	public static final int MAX_CRITERION_LENGTH = 240;

	public enum Format { PRACTICE, EXAM }

	public List<String> writingCriteriaOrEmpty() {
		return writingCriteria == null ? List.of() : writingCriteria;
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Header(
			@Size(max = 120) String centerName,
			@Size(max = 100) String className,
			@Size(max = 40) String examCode,
			@NotNull Level level,
			@Min(1) @Max(300) Integer durationMinutes) {}

	public record Vocabulary(
			@NotBlank @Size(max = 100) String word,
			@NotBlank @Size(max = 50) String partOfSpeech,
			@NotBlank @Size(max = 100) String pronunciation,
			@NotBlank @Size(max = 200) String meaning,
			@NotBlank @Size(max = 300) String example) {}

	public record Grammar(
			@NotBlank @Size(max = 100) String topic,
			@NotBlank @Size(max = 600) String usage,
			@NotBlank @Size(max = 300) String affirmative,
			@NotBlank @Size(max = 300) String negative,
			@NotBlank @Size(max = 300) String interrogative,
			@NotBlank @Size(max = 300) String signals,
			@NotBlank @Size(max = 600) String example) {}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Section(
			@NotBlank String code, @NotBlank String part, @NotBlank String title,
			int firstQuestion, int lastQuestion, BigDecimal points,
			@Size(max = 4000) String readingPassage, @Size(max = 4000) String listeningScript,
			@Min(1) @Max(300) Integer wordCount) {}
}
