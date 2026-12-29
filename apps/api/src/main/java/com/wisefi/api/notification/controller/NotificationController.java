package com.wisefi.api.notification.controller;

import java.util.Locale;
import java.util.Set;

import com.wisefi.api.notification.dto.response.MarkAllNotificationsReadResponse;
import com.wisefi.api.notification.dto.response.NotificationFeedResponse;
import com.wisefi.api.notification.dto.response.NotificationReadResponse;
import com.wisefi.api.notification.service.DeadlineReminderService;
import com.wisefi.api.notification.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
	private static final Set<String> SUPPORTED_ROLES = Set.of("student", "teacher");

	private final NotificationService notificationService;
	private final DeadlineReminderService deadlineReminderService;

	public NotificationController(NotificationService notificationService) {
		this(notificationService, null);
	}

	@Autowired
	public NotificationController(
			NotificationService notificationService,
			DeadlineReminderService deadlineReminderService) {
		this.notificationService = notificationService;
		this.deadlineReminderService = deadlineReminderService;
	}

	@GetMapping
	public ResponseEntity<NotificationFeedResponse> listNotifications(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(name = "filter", defaultValue = "all") String filter,
			@RequestParam(name = "limit", defaultValue = "20") int limit) {
		AuthenticatedRecipient recipient = requireRecipient(jwt);
		if ("student".equals(recipient.role()) && deadlineReminderService != null) {
			deadlineReminderService.scanForStudentIfDue(recipient.userId());
		}
		NotificationFeedResponse feed = notificationService.getFeed(
				recipient.userId(), recipient.role(), filter, limit);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(feed);
	}

	@PatchMapping("/{id}/read")
	public ResponseEntity<NotificationReadResponse> markRead(
			@PathVariable long id,
			@AuthenticationPrincipal Jwt jwt) {
		AuthenticatedRecipient recipient = requireRecipient(jwt);
		NotificationReadResponse updated = notificationService
				.markAsRead(recipient.userId(), recipient.role(), id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(updated);
	}

	@PatchMapping("/read-all")
	public ResponseEntity<MarkAllNotificationsReadResponse> markAllRead(
			@AuthenticationPrincipal Jwt jwt) {
		AuthenticatedRecipient recipient = requireRecipient(jwt);
		MarkAllNotificationsReadResponse response = notificationService.markAllAsRead(
				recipient.userId(), recipient.role());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
	}

	private static AuthenticatedRecipient requireRecipient(Jwt jwt) {
		if (jwt == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
		}
		String role = jwt.getClaimAsString("role");
		if (role == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Valid account role is required.");
		}
		String normalizedRole = role.trim().toLowerCase(Locale.ROOT);
		if (!SUPPORTED_ROLES.contains(normalizedRole)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Valid account role is required.");
		}
		String subject = jwt.getSubject();
		if (subject == null || subject.isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Valid user subject is required.");
		}
		try {
			return new AuthenticatedRecipient(Long.parseLong(subject), normalizedRole);
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Valid user subject is required.", exception);
		}
	}

	private record AuthenticatedRecipient(long userId, String role) {
	}
}
