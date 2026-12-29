package com.wisefi.api.notification.dto.response;

import java.util.List;

public record NotificationFeedResponse(
		long unreadCount,
		boolean hasMore,
		List<NotificationItemResponse> items
) {
}
