package com.wisefi.api.notification.controller;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.notification.dto.NotificationMetadata;
import com.wisefi.api.notification.dto.response.MarkAllNotificationsReadResponse;
import com.wisefi.api.notification.dto.response.NotificationFeedResponse;
import com.wisefi.api.notification.dto.response.NotificationItemResponse;
import com.wisefi.api.notification.dto.response.NotificationReadResponse;
import com.wisefi.api.notification.service.DeadlineReminderService;
import com.wisefi.api.notification.service.NotificationService;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, NotificationControllerTests.WebSecurityTestConfig.class})
class NotificationControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private NotificationService notificationService;

	@MockitoBean
	private DeadlineReminderService deadlineReminderService;

	@MockitoBean
	private UserRepository users;

	@MockitoBean
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	private void stubToken(String rawToken, String subject, String role) {
		Jwt jwt = Jwt.withTokenValue(rawToken)
				.header("alg", "HS256")
				.subject(subject)
				.claim("role", role)
				.build();
		when(jwtDecoder.decode(rawToken)).thenReturn(jwt);
	}

	@Test
	void endpointsRequireAuthentication() throws Exception {
		mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
		mvc.perform(patch("/api/notifications/1/read")).andExpect(status().isUnauthorized());
		mvc.perform(patch("/api/notifications/read-all")).andExpect(status().isUnauthorized());
		verifyNoInteractions(notificationService);
	}

	@Test
	void ac5_studentFeedTriggersDeadlineScanAndReturnsUnreadCountAndItems() throws Exception {
		stubToken("student-token", "7", "student");
		var item = new NotificationItemResponse(
				101L,
				7L,
				"student",
				"ASSIGNMENT_CREATED",
				"Bài tập mới được giao",
				"You have a new assignment from Đinh Thị Mừng",
				new NotificationMetadata("Đinh Thị Mừng", "Unit 4 Exam", null, 501L, null, 101L, "ENG-10A", null),
				"/assignments/501/pre-exam",
				false,
				Instant.parse("2026-12-29T02:30:00Z")
		);
		when(notificationService.getFeed(7L, "student", "unread", 20))
				.thenReturn(new NotificationFeedResponse(1L, false, List.of(item)));

		mvc.perform(get("/api/notifications?filter=unread&limit=20")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(1))
				.andExpect(jsonPath("$.items[0].message").value("You have a new assignment from Đinh Thị Mừng"))
				.andExpect(jsonPath("$.items[0].isRead").value(false))
				.andExpect(jsonPath("$.items[0].targetUrl").value("/assignments/501/pre-exam"));

		verify(deadlineReminderService).scanForStudentIfDue(7L);
	}

	@Test
	void ac5_markReadAndMarkAllReadEnforceOwnershipAndUpdateCounts() throws Exception {
		stubToken("teacher-token", "10", "teacher");
		var readItem = new NotificationItemResponse(
				202L,
				10L,
				"teacher",
				"AI_GRADING_READY",
				"AI đã chấm xong lô bài nộp",
				"4 submissions are ready for review",
				new NotificationMetadata("Đinh Thị Mừng", "Unit 4 Exam", 4, 501L, 9004L, 101L, "ENG-10A", null),
				"/classes/101/assignments/501/submissions?status=pending_review",
				true,
				Instant.parse("2026-12-29T02:45:00Z")
		);
		when(notificationService.markAsRead(10L, "teacher", 202L))
				.thenReturn(Optional.of(new NotificationReadResponse(readItem, 0L)));
		when(notificationService.markAsRead(10L, "teacher", 999L))
				.thenReturn(Optional.empty());
		when(notificationService.markAllAsRead(10L, "teacher"))
				.thenReturn(new MarkAllNotificationsReadResponse(3, 0L));

		mvc.perform(patch("/api/notifications/202/read")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.notification.isRead").value(true))
				.andExpect(jsonPath("$.unreadCount").value(0));

		mvc.perform(patch("/api/notifications/999/read")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isNotFound());

		mvc.perform(patch("/api/notifications/read-all")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.updatedCount").value(3))
				.andExpect(jsonPath("$.unreadCount").value(0));
	}
}
