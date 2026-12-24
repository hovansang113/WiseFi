package com.wisefi.api.writing.controller;

import java.time.Instant;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.writing.dto.response.WritingAssignmentContext;
import com.wisefi.api.writing.dto.response.WritingDraftResponse;
import com.wisefi.api.writing.service.WritingDraftService;
import com.wisefi.api.writing.service.WritingDraftService.DraftErrorCode;
import com.wisefi.api.writing.service.WritingDraftService.WritingDraftException;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentWritingDraftController.class)
@Import({SecurityConfig.class, StudentWritingDraftControllerTests.WebSecurityTestConfig.class})
class StudentWritingDraftControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private WritingDraftService writingDraftService;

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
	void draftEndpointsRequireAuthentication() throws Exception {
		mvc.perform(get("/api/student/assignments/10/draft"))
				.andExpect(status().isUnauthorized());
		mvc.perform(put("/api/student/assignments/10/draft")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"hello\"}"))
				.andExpect(status().isUnauthorized());
		verifyNoInteractions(writingDraftService);
	}

	@Test
	void draftEndpointsRejectTeacherRole() throws Exception {
		stubToken("teacher-token", "10", "teacher");

		mvc.perform(get("/api/student/assignments/10/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(writingDraftService);
	}

	@Test
	void getDraftReturnsSavedDraftAndAssignmentContext() throws Exception {
		stubToken("student-token", "7", "student");
		var context = new WritingAssignmentContext(
				10L, 100L, "ENG-10A", "Tieng Anh 10", "Unit 4 Essay",
				"Answer all questions.", "Write about your weekend.", null, null,
				"practice", null, null, false, false, true, java.util.List.of(), java.util.List.of());
		var response = new WritingDraftResponse(
				55L, 10L, "On weekends I play football.", 5, 2L, Instant.parse("2026-12-23T03:00:00Z"),
				null, null, null, java.util.Map.of(), context);
		when(writingDraftService.getDraft(7L, 10L)).thenReturn(response);

		mvc.perform(get("/api/student/assignments/10/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.draftId").value(55))
				.andExpect(jsonPath("$.content").value("On weekends I play football."))
				.andExpect(jsonPath("$.wordCount").value(5))
				.andExpect(jsonPath("$.version").value(2))
				.andExpect(jsonPath("$.assignment.classroomCode").value("ENG-10A"));
	}

	@Test
	void putDraftReturnsConflictWhenVersionMismatches() throws Exception {
		stubToken("student-token", "7", "student");
		when(writingDraftService.saveDraft(eq(7L), eq(10L), any()))
				.thenThrow(new WritingDraftException(DraftErrorCode.VERSION_CONFLICT, "Version mismatch"));

		mvc.perform(put("/api/student/assignments/10/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"older draft\",\"expectedVersion\":1}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errorCode").value("VERSION_CONFLICT"));
	}

	@Test
	void putDraftValidatesNonNullContent() throws Exception {
		stubToken("student-token", "7", "student");

		mvc.perform(put("/api/student/assignments/10/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.invalidFields[0]").value("content"));
		verifyNoInteractions(writingDraftService);
	}
}
