package com.wisefi.api.exam.dto;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExamContent(
		@NotBlank @Size(max = 160) String title,
		@NotNull @Size(max = 1000) String instructions,
		@NotNull @Size(min = 1, max = MAX_QUESTIONS) List<@NotNull @Valid Question> questions) {
	public static final int MAX_QUESTIONS = 20;
	public static final List<String> OPTION_LABELS = List.of("A", "B", "C", "D");

	public record Question(
			@NotBlank @Size(max = 3000) String prompt,
			@NotBlank @Size(max = 100) String topic,
			@NotNull @Size(min = 4, max = 4) List<@NotBlank @Size(max = 400) String> options,
			@NotNull @Min(0) @Max(3) Integer correctOption) {
		@AssertTrue(message = "Answer choices must be distinct.")
		@JsonIgnore
		public boolean isOptionsDistinct() {
			if (options == null || options.stream().anyMatch(option -> option == null)) {
				return true;
			}
			var normalized = new HashSet<String>();
			return options.stream().allMatch(option -> normalized.add(option.strip().toLowerCase(Locale.ROOT)));
		}
	}
}
