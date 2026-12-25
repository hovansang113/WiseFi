package com.wisefi.api.exam.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

import com.wisefi.api.exam.dto.ExamContent.QuestionType;
import com.wisefi.api.exam.dto.ExamLayout;
import com.wisefi.api.exam.dto.ExamLayout.Format;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
import com.wisefi.api.exam.integration.document.DocumentTextExtractor;
import com.wisefi.api.exam.integration.openrouter.OpenRouterExamClient;
import com.wisefi.api.exam.integration.openrouter.TemplateOutput;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ExamTemplateTests {
	@Test
	void examUsesTheSampleQuestionRangesAndAllocatesExactlyTenPoints() {
		var content = generate(Format.EXAM, null);
		assertThat(content.layout().header().durationMinutes()).isEqualTo(60);
		assertThat(content.layout().sections()).extracting(ExamLayout.Section::firstQuestion)
				.containsExactly(1, 11, 21, 26, 31, 36, 41);
		assertThat(content.layout().sections()).extracting(ExamLayout.Section::lastQuestion)
				.containsExactly(10, 20, 25, 30, 35, 40, 41);
		assertThat(content.layout().sections().getFirst().listeningScript()).isNotBlank();
		assertThat(content.layout().sections().get(3).readingPassage()).isNotBlank();
		assertThat(content.questions().get(30).options()).containsExactly("True", "False");
		assertThat(content.questions().get(35).type()).isEqualTo(QuestionType.SENTENCE_REWRITE);
		assertThat(content.questions().getLast().type()).isEqualTo(QuestionType.ESSAY);
		assertThat(content.questions().stream().map(question -> question.points()).reduce(BigDecimal.ZERO, BigDecimal::add))
				.isEqualByComparingTo(BigDecimal.TEN);
	}

	@Test
	void practiceUsesAllThreeExerciseGroupsAndIncludesLessonNotesAndAnswerExplanations() {
		var content = generate(Format.PRACTICE, 5);
		assertThat(content.layout().learningObjectives()).hasSize(2);
		assertThat(content.layout().vocabulary()).hasSize(5);
		assertThat(content.layout().grammar().interrogative()).isNotBlank();
		assertThat(content.layout().sections()).extracting(ExamLayout.Section::lastQuestion).containsExactly(2, 4, 5);
		assertThat(content.questions()).extracting(question -> question.type()).containsExactly(
				QuestionType.MULTIPLE_CHOICE, QuestionType.MULTIPLE_CHOICE, QuestionType.WORD_FORM,
				QuestionType.WORD_FORM, QuestionType.WORD_ORDER);
		assertThat(content.questions()).allSatisfy(question -> {
			assertThat(question.hint()).isNotBlank();
			assertThat(question.explanation()).isNotBlank();
		});
	}

	@Test
	void rejectsAnExamCountThatDoesNotMatchTheSampleBeforeCallingAi() {
		var client = mock(OpenRouterExamClient.class);
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var service = new ExamGenerationService(client, new DocumentTextExtractor(), factory.getValidator(),
					JsonMapper.builder().build());
			assertThatThrownBy(() -> service.generate(request(Format.EXAM, 20), null))
					.isInstanceOfSatisfying(ResponseStatusException.class,
							error -> assertThat(error.getStatusCode().value()).isEqualTo(400));
			verifyNoInteractions(client);
		}
	}

	private static com.wisefi.api.exam.dto.ExamContent generate(Format format, Integer count) {
		var client = mock(OpenRouterExamClient.class);
		when(client.generateTemplate(anyString())).thenReturn(templateOutput(format, count == null ? 41 : count));
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var service = new ExamGenerationService(client, new DocumentTextExtractor(), factory.getValidator(),
					JsonMapper.builder().build());
			return service.generate(request(format, count), null).content();
		}
	}

	static TemplateOutput templateOutput(Format format, int count) {
		var plan = ExamTemplate.groups(format, count);
		boolean practice = format == Format.PRACTICE;
		var groups = plan.stream().map(group -> new TemplateOutput.Group(group.code(),
				group.stimulus() == ExamTemplate.Stimulus.NONE ? "" : "The library opens at seven.",
				IntStream.range(0, group.count()).mapToObj(i -> item(group.type(), practice)).toList())).toList();
		var vocabulary = IntStream.range(0, 5).mapToObj(i -> new ExamLayout.Vocabulary(
				"open" + i, "verb", "/ˈəʊpən/", "mở", "The library opens at seven.")).toList();
		var grammar = new ExamLayout.Grammar("Present simple", "Daily habits", "I read.",
				"I do not read.", "Do I read?", "every day", "She reads every day.");
		return new TemplateOutput("Daily habits", "Answer all questions.",
				practice ? List.of("Name routines", "Describe a habit") : List.of(), practice ? vocabulary : List.of(),
				practice ? List.of(grammar) : List.of(), groups);
	}

	private static TemplateOutput.Item item(QuestionType type, boolean practice) {
		var choices = type == QuestionType.MULTIPLE_CHOICE
				? List.of("read", "reads", "reading", "to read") : List.<String>of();
		String answer = switch (type) {
			case MULTIPLE_CHOICE -> "B";
			case TRUE_FALSE -> "T";
			default -> "She reads every day.";
		};
		return new TemplateOutput.Item("Complete the task.", "Daily habits", choices, answer,
				"Use the present simple.", practice ? "Look for the subject." : "");
	}

	private static GenerateExamRequest request(Format format, Integer count) {
		return new GenerateExamRequest("Daily habits", GenerateExamRequest.Level.A2, null, count, format, null);
	}
}
