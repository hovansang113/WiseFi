package com.wisefi.api.exam.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.ExamContent.Question;
import com.wisefi.api.exam.dto.ExamContent.QuestionType;
import com.wisefi.api.exam.dto.ExamLayout;
import com.wisefi.api.exam.dto.ExamLayout.Format;
import com.wisefi.api.exam.dto.ExamLayout.Section;
import com.wisefi.api.exam.integration.openrouter.TemplateOutput;

import static com.wisefi.api.exam.dto.ExamContent.QuestionType.*;

final class ExamTemplate {
	private static final String LISTENING = "PART A. LISTENING";
	private static final String LANGUAGE = "PART B. VOCABULARY AND GRAMMAR";
	private static final String READING = "PART C. READING";
	private static final String WRITING = "PART D. WRITING";
	private static final String EXERCISES = "IV. BÀI TẬP";

	enum Stimulus { NONE, READING_PASSAGE, LISTENING_SCRIPT }

	record Group(String code, String part, String instruction, QuestionType type, int count,
			BigDecimal pointsPerQuestion, Stimulus stimulus) {
		Section section(int firstQuestion, String text, Integer essayWordCount, Format format) {
			return new Section(code, part, instruction, firstQuestion, firstQuestion + count - 1,
					format == Format.EXAM ? pointsPerQuestion.multiply(BigDecimal.valueOf(count)) : null,
					stimulus == Stimulus.READING_PASSAGE ? text : null,
					stimulus == Stimulus.LISTENING_SCRIPT ? text : null,
					type == ESSAY ? essayWordCount : null);
		}
	}

	private static final List<Group> EXAM_GROUPS = List.of(
			new Group("A1", LISTENING, "I. Listen and choose the correct answer.",
					MULTIPLE_CHOICE, 10, new BigDecimal("0.20"), Stimulus.LISTENING_SCRIPT),
			group("B1", LANGUAGE, "I. Choose the best answer.", MULTIPLE_CHOICE, 10, "0.20"),
			group("B2", LANGUAGE, "II. Give the correct form of the word.", WORD_FORM, 5, "0.20"),
			new Group("C1", READING, "I. Read and choose the correct answer.",
					MULTIPLE_CHOICE, 5, new BigDecimal("0.25"), Stimulus.READING_PASSAGE),
			new Group("C2", READING, "II. Read and decide True (T) or False (F).",
					TRUE_FALSE, 5, new BigDecimal("0.25"), Stimulus.READING_PASSAGE),
			group("D1", WRITING, "I. Rewrite the sentences.", SENTENCE_REWRITE, 5, "0.20"),
			group("D2", WRITING, "II. Write about the topic.", ESSAY, 1, "1.50"));

	static List<Group> groups(Format format, int questionCount) {
		if (format == Format.EXAM) {
			return EXAM_GROUPS;
		}
		int base = questionCount / 3;
		int remainder = questionCount % 3;
		return List.of(
				group("P1", EXERCISES, "Bài 1. Nhận biết - Choose the best answer.",
						MULTIPLE_CHOICE, base + (remainder > 0 ? 1 : 0), "1"),
				group("P2", EXERCISES, "Bài 2. Thông hiểu - Put the verbs in the correct form.",
						WORD_FORM, base + (remainder > 1 ? 1 : 0), "1"),
				group("P3", EXERCISES, "Bài 3. Vận dụng - Put the words in the correct order.",
						WORD_ORDER, base, "1"));
	}

	static ExamContent assemble(Format format, ExamLayout.Header header, Integer essayWordCount,
			List<Group> plan, TemplateOutput output, List<String> writingCriteria) {
		require(output != null && output.groups() != null && output.groups().size() == plan.size());
		require(output.grammar() != null && output.grammar().size() == (format == Format.PRACTICE ? 1 : 0));

		var sections = new ArrayList<Section>();
		var questions = new ArrayList<Question>();
		for (int groupIndex = 0; groupIndex < plan.size(); groupIndex++) {
			Group group = plan.get(groupIndex);
			var generated = output.groups().get(groupIndex);
			require(generated != null && group.code().equals(generated.code()) && generated.questions() != null
					&& generated.questions().size() == group.count());
			sections.add(group.section(questions.size() + 1, generated.stimulus(), essayWordCount, format));
			for (var item : generated.questions()) {
				questions.add(question(group, item, format));
			}
		}

		boolean practice = format == Format.PRACTICE;
		var layout = new ExamLayout(format, header, practice ? null : BigDecimal.TEN,
				output.learningObjectives(), output.vocabulary(), practice ? output.grammar().getFirst() : null,
				sections, writingCriteria);
		return new ExamContent(output.title(), output.instructions(), questions, layout);
	}

	static boolean matches(ExamContent content) {
		var layout = content.layout();
		int count = content.questions().size();
		if (layout == null) {
			return count <= ExamContent.MAX_QUESTIONS
					&& content.questions().stream().allMatch(question -> question.type() == null
							&& question.points() == null && blank(question.hint()) && blank(question.explanation()));
		}
		boolean exam = layout.format() == Format.EXAM;
		if (exam ? count != ExamContent.EXAM_QUESTION_COUNT : count < 3 || count > ExamContent.MAX_QUESTIONS) {
			return false;
		}
		if (exam) {
			if (!sameScore(layout.totalPoints(), BigDecimal.TEN) || !Integer.valueOf(60).equals(layout.header().durationMinutes())
					|| !empty(layout.learningObjectives()) || !empty(layout.vocabulary()) || layout.grammar() != null) {
				return false;
			}
		} else if (layout.totalPoints() != null || !blank(layout.header().examCode()) || !empty(layout.writingCriteria())
				|| layout.learningObjectives() == null
				|| layout.learningObjectives().size() != 2 || layout.vocabulary() == null
				|| layout.vocabulary().size() != 5 || layout.grammar() == null) {
			return false;
		}

		var plan = groups(layout.format(), count);
		if (layout.sections().size() != plan.size()) {
			return false;
		}
		int start = 0;
		for (int i = 0; i < plan.size(); i++) {
			Group group = plan.get(i);
			Section section = layout.sections().get(i);
			String stimulus = group.stimulus() == Stimulus.LISTENING_SCRIPT
					? section.listeningScript() : section.readingPassage();
			Section expected = group.section(start + 1, stimulus, section.wordCount(), layout.format());
			if (!sameSection(section, expected) || (group.stimulus() != Stimulus.NONE && blank(stimulus))
					|| (group.type() == ESSAY && (section.wordCount() == null || section.wordCount() < 30))) {
				return false;
			}
			for (var question : content.questions().subList(start, start + group.count())) {
				if (question.type() != group.type() || !sameScore(question.points(), group.pointsPerQuestion())
						|| (exam ? !blank(question.hint()) : blank(question.hint()) || blank(question.explanation()))) {
					return false;
				}
				if (group.type() == TRUE_FALSE && !List.of("True", "False").equals(question.options())) {
					return false;
				}
			}
			start += group.count();
		}
		return true;
	}

	private static Question question(Group group, TemplateOutput.Item item, Format format) {
		require(item != null && !blank(item.answer()) && item.options() != null);
		var labels = group.type().choiceLabels();
		boolean multipleChoice = group.type() == MULTIPLE_CHOICE;
		require(multipleChoice || item.options().isEmpty());
		List<String> options = group.type() == TRUE_FALSE ? List.of("True", "False") : item.options();
		Integer correctOption = labels.isEmpty() ? null : labels.indexOf(item.answer().strip());
		return new Question(item.prompt(), item.topic(), options, correctOption, group.type(),
				group.pointsPerQuestion(), labels.isEmpty() ? item.answer().strip() : null,
				blank(item.explanation()) ? null : item.explanation(), format == Format.PRACTICE ? item.hint() : null);
	}

	private static boolean sameSection(Section actual, Section expected) {
		return actual.code().equals(expected.code()) && actual.part().equals(expected.part())
				&& actual.title().equals(expected.title()) && actual.firstQuestion() == expected.firstQuestion()
				&& actual.lastQuestion() == expected.lastQuestion() && sameScore(actual.points(), expected.points())
				&& java.util.Objects.equals(actual.readingPassage(), expected.readingPassage())
				&& java.util.Objects.equals(actual.listeningScript(), expected.listeningScript())
				&& java.util.Objects.equals(actual.wordCount(), expected.wordCount());
	}

	private static boolean sameScore(BigDecimal left, BigDecimal right) {
		return left == null || right == null ? left == right : left.compareTo(right) == 0;
	}

	private static Group group(String code, String part, String instruction, QuestionType type, int count, String points) {
		return new Group(code, part, instruction, type, count, new BigDecimal(points), Stimulus.NONE);
	}

	private static boolean blank(String value) {
		return value == null || value.isBlank();
	}

	private static boolean empty(List<?> values) {
		return values == null || values.isEmpty();
	}

	private static void require(boolean condition) {
		if (!condition) {
			throw new IllegalArgumentException("Generated content does not match the exam template");
		}
	}

	private ExamTemplate() {}
}
