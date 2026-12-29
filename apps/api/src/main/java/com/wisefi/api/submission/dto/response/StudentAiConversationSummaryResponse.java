package com.wisefi.api.submission.dto.response;

import java.time.Instant;

public record StudentAiConversationSummaryResponse(
		long conversationId,
		long assignmentId,
		long attemptId,
		long classroomId,
		String classroomCode,
		String classroomName,
		String assignmentTitle,
		String questionId,
		String questionType,
		String sectionLabel,
		String topicLabel,
		String questionPreview,
		Instant updatedAt,
		long messageCount
) {
}
