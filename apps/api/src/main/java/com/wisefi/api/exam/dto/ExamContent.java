package com.wisefi.api.exam.dto;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ExamContent(
		@NotBlank @Size(max = 160) String title,
		@NotNull @Size(max = 1000) String instructions,
		@NotNull @Size(min = 1, max = EXAM_QUESTION_COUNT) List<@NotNull @Valid Question> questions,
		@Valid ExamLayout layout) {
	public static final int MAX_QUESTIONS = 20;
	public static final int EXAM_QUESTION_COUNT = 41;
	public static final List<String> OPTION_LABELS = List.of("A", "B", "C", "D");
	public static final List<String> TRUE_FALSE_LABELS = List.of("T", "F");

	public ExamContent(String title, String instructions, List<Question> questions) {
		this(title, instructions, questions, null);
	}

	public enum QuestionType {
		MULTIPLE_CHOICE, TRUE_FALSE, WORD_FORM, WORD_ORDER, SENTENCE_REWRITE, ESSAY;

		public List<String> choiceLabels() {
			return switch (this) {
				case MULTIPLE_CHOICE -> OPTION_LABELS;
				case TRUE_FALSE -> TRUE_FALSE_LABELS;
				default -> List.of();
			};
		}
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Question(
			@NotBlank @Size(max = 3000) String prompt,
			@NotBlank @Size(max = 100) String topic,
			@NotNull @Size(max = 4) List<@NotBlank @Size(max = 400) String> options,
			@Min(0) @Max(3) Integer correctOption,
			QuestionType type,
			@DecimalMin("0.01") @Digits(integer = 2, fraction = 2) BigDecimal points,
			@Size(max = 3000) String answerText,
			@Size(max = 1000) String explanation,
			@Size(max = 500) String hint) {
		public Question(String prompt, String topic, List<String> options, Integer correctOption) {
			this(prompt, topic, options, correctOption, null, null, null, null, null);
		}

		@JsonIgnore
		public QuestionType typeOrDefault() {
			return type == null ? QuestionType.MULTIPLE_CHOICE : type;
		}

		@AssertTrue(message = "The answer must match the question type.")
		@JsonIgnore
		public boolean isValidAnswer() {
			if (options == null) {
				return false;
			}
			int choiceCount = typeOrDefault().choiceLabels().size();
			if (choiceCount == 0) {
				return options.isEmpty() && correctOption == null && answerText != null && !answerText.isBlank();
			}
			var normalized = new HashSet<String>();
			return options.size() == choiceCount && correctOption != null && correctOption >= 0
					&& correctOption < choiceCount && (answerText == null || answerText.isBlank())
					&& options.stream().allMatch(option -> option != null
							&& normalized.add(option.strip().toLowerCase(Locale.ROOT)));
		}
	}
}
