package com.wisefi.api.proctor.dto;

public record ProctorEvidenceResponse(
		long id,
		long eventId,
		String format,
		int byteSize,
		int width,
		int height) {
}
