package com.wisefi.api.submission.dto.response;

import java.util.List;

public record AdditionalTextSubmissionResponse(List<Item> items, int acceptedCount) {
	public record Student(long id, String name) {}
	public record Item(String source, Long studentId, String studentName, Integer wordCount,
			Integer minWords, Integer maxWords, boolean valid, String error, Long attemptId) {}
}
