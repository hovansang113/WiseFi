package com.wisefi.api.submission.dto.response;

import java.util.List;

public record StudentWeakTopicsResponse(
		List<WeakTopicItem> weakTopics,
		List<ExamWeaknessSummary> exams
) {
	public StudentWeakTopicsResponse(List<WeakTopicItem> weakTopics) {
		this(weakTopics, List.of());
	}

	public record ExamWeaknessSummary(
			long assignmentId,
			String classroomCode,
			String classroomName,
			String assignmentTitle,
			List<TopicWeakness> weakTopics,
			String summary
	) {
	}

	public record TopicWeakness(
			String topic,
			String explanation,
			String recommendation
	) {
	}

	public record WeakTopicItem(
			String topic,
			int incorrectCount,
			int reviewCount,
			String explanation,
			String recommendation,
			List<QuestionReference> references
	) {
	}

	public record QuestionReference(
			long assignmentId,
			String classroomCode,
			String assignmentTitle,
			List<String> questionIds
	) {
	}
}
