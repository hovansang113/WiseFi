package com.wisefi.api.writing.dto.response;

import java.time.Instant;
import java.util.Map;

public record WritingDraftResponse(
		Long draftId,
		long assignmentId,
		String content,
		int wordCount,
		long version,
		Instant savedAt,
		Long attemptId,
		String attemptStatus,
		Integer remainingSeconds,
		Instant submittedAt,
		Instant deadlineAt,
		Map<String, String> answers,
		WritingAssignmentContext assignment
) {
	public WritingDraftResponse(
			Long draftId,
			long assignmentId,
			String content,
			int wordCount,
			long version,
			Instant savedAt,
			Long attemptId,
			String attemptStatus,
			Integer remainingSeconds,
			Map<String, String> answers,
			WritingAssignmentContext assignment) {
		this(
				draftId,
				assignmentId,
				content,
				wordCount,
				version,
				savedAt,
				attemptId,
				attemptStatus,
				remainingSeconds,
				null,
				null,
				answers,
				assignment);
	}
}
