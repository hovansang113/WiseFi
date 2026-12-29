package com.wisefi.api.submission.dto.response;

import java.time.Instant;
import java.util.List;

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
		List<Message> messages
) {
	public StudentAiConversationResponse(
			long conversationId, long assignmentId, long attemptId, String questionId,
			String questionType, String sectionLabel, String topicLabel, String questionPreview,
			Instant updatedAt, List<Message> messages) {
		this(conversationId, assignmentId, attemptId, questionId, questionType, sectionLabel,
				topicLabel, questionPreview, questionPreview, null, null, null, updatedAt, messages);
	}

	public record Message(
			Long id,
			String role,
			String content,
			boolean offTopic,
			Instant createdAt
	) {
	}
}
