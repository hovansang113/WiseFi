package com.wisefi.api.writing.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record WritingAssignmentContext(
		long id,
		long classroomId,
		String classroomCode,
		String classroomName,
		String title,
		String instructions,
		String prompt,
		Integer minWords,
		Integer maxWords,
		String mode,
		Integer durationSeconds,
		Instant dueAt,
		boolean monitorTab,
		boolean cameraRequired,
		boolean editable,
		List<ExamQuestionItem> questions,
		List<ExamSectionItem> sections
) {
	public record ExamQuestionItem(
			String id,
			String type,
			String prompt,
			String topic,
			BigDecimal points,
			Map<String, String> options,
			String hint,
			Integer minWords,
			Integer maxWords
	) {
		public ExamQuestionItem(
				String id,
				String type,
				String prompt,
				String topic,
				BigDecimal points,
				Map<String, String> options,
				String hint) {
			this(id, type, prompt, topic, points, options, hint, null, null);
		}
	}

	public record ExamSectionItem(
			String code,
			String part,
			String title,
			int firstQuestion,
			int lastQuestion,
			BigDecimal points,
			String readingPassage,
			String listeningScript
	) {
	}
}
