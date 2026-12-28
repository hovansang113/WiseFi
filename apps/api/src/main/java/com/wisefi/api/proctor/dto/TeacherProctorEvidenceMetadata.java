package com.wisefi.api.proctor.dto;

public record TeacherProctorEvidenceMetadata(
		long id,
		String format,
		int byteSize,
		int width,
		int height) {
}
