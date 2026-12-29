package com.wisefi.api.notification.dto.response;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.wisefi.api.notification.dto.NotificationMetadata;

public record NotificationItemResponse(
		long id,
		long recipientId,
		String role,
		String type,
		String title,
		String message,
		NotificationMetadata metadata,
		String targetUrl,
		@JsonProperty("isRead") boolean isRead,
		Instant createdAt
) {
}
