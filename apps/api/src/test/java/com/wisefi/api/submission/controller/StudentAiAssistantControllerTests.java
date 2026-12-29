package com.wisefi.api.submission.controller;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.submission.dto.request.StudentAiAssistantRequest;
import com.wisefi.api.submission.dto.response.StudentAiConversationResponse;
import com.wisefi.api.submission.dto.response.StudentAiConversationResponse.Message;
import com.wisefi.api.submission.dto.response.StudentAiConversationSummaryResponse;
import com.wisefi.api.submission.service.StudentAiAssistantService;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentAiAssistantController.class)
@Import({SecurityConfig.class, StudentAiAssistantControllerTests.WebSecurityTestConfig.class})
class StudentAiAssistantControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private StudentAiAssistantService assistantService;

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
	void requiresStudentAuthentication() throws Exception {
		mvc.perform(get("/api/student/ai-conversations"))
				.andExpect(status().isUnauthorized());

		stubToken("teacher-token", "10", "teacher");
		mvc.perform(post("/api/student/assignments/502/ai-assistant")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"questionId\":\"q2\"}"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(assistantService);
	}

	@Test
	void asksAssistantAndListsConversationsForStudent() throws Exception {
		stubToken("student-token", "7", "student");
		Instant now = Instant.parse("2026-12-29T02:00:00Z");
		var conv = new StudentAiConversationResponse(
				42L, 502L, 9001L, "q2", "MULTIPLE_CHOICE", "time management", "time management",
				"According to the speaker...", now,
				List.of(new Message(1L, "assistant", "Đáp án đúng là B.", false, now)));
		when(assistantService.askAssistant(eq(7L), eq(502L), any(StudentAiAssistantRequest.class)))
				.thenReturn(conv);

		mvc.perform(post("/api/student/assignments/502/ai-assistant")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"questionId\":\"q2\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conversationId").value(42))
				.andExpect(jsonPath("$.messages[0].content").value("Đáp án đúng là B."));

		when(assistantService.getConversation(7L, 502L, "q2")).thenReturn(Optional.of(conv));
		mvc.perform(get("/api/student/assignments/502/ai-assistant/q2")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.questionId").value("q2"));

		when(assistantService.listConversations(7L)).thenReturn(List.of(
				new StudentAiConversationSummaryResponse(
						42L, 502L, 9001L, 101L, "ENG-10A", "Tiếng Anh 10", "Exam final",
						"q2", "MULTIPLE_CHOICE", "time management", "time management",
						"According to the speaker...", now, 1L)));
		mvc.perform(get("/api/student/ai-conversations")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].assignmentTitle").value("Exam final"));
	}
}
