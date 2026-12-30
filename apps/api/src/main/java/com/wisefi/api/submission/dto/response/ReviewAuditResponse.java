package com.wisefi.api.submission.dto.response;

import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

public record ReviewAuditResponse(List<Entry> entries) {
	public record Entry(long id, long revision, String target, JsonNode beforeValue, JsonNode afterValue,
			Instant changedAt, long teacherId, String reason) {}
}
