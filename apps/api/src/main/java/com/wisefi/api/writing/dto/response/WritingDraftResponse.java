package com.wisefi.api.writing.dto.response;

import java.time.Instant;

public record WritingDraftResponse(
		Long draftId,
		long assignmentId,
		String content,
		int wordCount,
		long version,
		Instant savedAt,
		WritingAssignmentContext assignment
) {
}
