package com.wisefi.api.submission.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record StudentAiConversationResponse(
		long conversationId,
		long assignmentId,
		long attemptId,
		String questionId,
		String questionType,
		String sectionLabel,
		String topicLabel,
		String questionPreview,
		String questionText,
		String studentAnswer,
		String correctAnswer,
		String correctnessStatus,
		Instant updatedAt,
		List<Message> messages,
		PracticeWorksheetView worksheet,
		PracticeEvaluationView evaluation
) {
	public StudentAiConversationResponse(
			long conversationId, long assignmentId, long attemptId, String questionId,
			String questionType, String sectionLabel, String topicLabel, String questionPreview,
			Instant updatedAt, List<Message> messages) {
		this(conversationId, assignmentId, attemptId, questionId, questionType, sectionLabel,
				topicLabel, questionPreview, questionPreview, null, null, null, updatedAt, messages, null, null);
	}

	public StudentAiConversationResponse(
			long conversationId, long assignmentId, long attemptId, String questionId,
			String questionType, String sectionLabel, String topicLabel, String questionPreview,
			String questionText, String studentAnswer, String correctAnswer, String correctnessStatus,
			Instant updatedAt, List<Message> messages) {
		this(conversationId, assignmentId, attemptId, questionId, questionType, sectionLabel,
				topicLabel, questionPreview, questionText, studentAnswer, correctAnswer, correctnessStatus,
				updatedAt, messages, null, null);
	}

	public record Message(
			Long id,
			String role,
			String content,
			boolean offTopic,
			Instant createdAt
	) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record PracticeWorksheetView(
			String title,
			List<PracticeQuestionView> questions
	) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record PracticeQuestionView(
			String id,
			String type,
			String topic,
			String instruction,
			String prompt,
			Map<String, String> options,
			Integer blankCount,
			String hint,
			String starter
	) {
		public PracticeQuestionView(
				String id, String type, String topic, String instruction,
				String prompt, Map<String, String> options, Integer blankCount) {
			this(id, type, topic, instruction, prompt, options, blankCount, null, null);
		}

		public PracticeQuestionView(
				String id, String type, String topic, String instruction,
				String prompt, Map<String, String> options) {
			this(id, type, topic, instruction, prompt, options, null, null, null);
		}
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record PracticeEvaluationView(
			String overallPerformance,
			List<String> strongTopics,
			List<String> weakTopics,
			List<String> suggestions,
			Map<String, String> submittedAnswers,
			List<PracticeQuestionFeedback> items
	) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record PracticeQuestionFeedback(
			String questionId,
			String status,
			String studentAnswer,
			String correctAnswer,
			String explanation,
			List<String> examples
	) {
	}
}
