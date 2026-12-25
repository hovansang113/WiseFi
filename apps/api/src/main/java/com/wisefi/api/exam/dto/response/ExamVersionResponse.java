package com.wisefi.api.exam.dto.response;

import java.time.Instant;

import com.wisefi.api.exam.dto.ExamContent;

public record ExamVersionResponse(long versionId, ExamContent content, String prompt, String sourceName,
		Instant approvedAt, ListeningAudioInfo listeningAudio) {
	public record Summary(long versionId, String title, Instant approvedAt) {
	}
}
