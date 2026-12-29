package com.wisefi.api.notification.dto.response;

public record NotificationReadResponse(
		NotificationItemResponse notification,
		long unreadCount
) {
}
