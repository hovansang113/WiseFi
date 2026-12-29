package com.wisefi.api.notification.dto.response;

public record MarkAllNotificationsReadResponse(
		int updatedCount,
		long unreadCount
) {
}
