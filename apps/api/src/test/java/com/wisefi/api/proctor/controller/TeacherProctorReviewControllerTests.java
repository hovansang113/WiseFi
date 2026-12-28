package com.wisefi.api.proctor.controller;

import java.time.Instant;
import java.util.List;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.proctor.dto.ProctorTimelineItem;
import com.wisefi.api.proctor.dto.TeacherProctorEventSummary;
import com.wisefi.api.proctor.service.TeacherProctorReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeacherProctorReviewController.class)
@Import({SecurityConfig.class, TeacherProctorReviewControllerTests.WebSecurityTestConfig.class})
class TeacherProctorReviewControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private TeacherProctorReviewService service;

	@MockitoBean
	private com.wisefi.api.user.repository.UserRepository users;

	@MockitoBean
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	private void stubToken(String rawToken, String subject, String role) {
		Jwt jwt = Jwt.withTokenValue(rawToken)
				.header("alg", "HS256")
				.subject(subject)
				.claim("role", role)
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.build();
		when(jwtDecoder.decode(rawToken)).thenReturn(jwt);
	}

	@Test
	void deniesNonTeacherBeforeCallingReviewService() throws Exception {
		stubToken("student-token", "7", "student");

		mvc.perform(get("/api/teacher/assignments/41/proctor-events")
					.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isForbidden());

		verifyNoInteractions(service);
	}

	@Test
	void returnsPaginatedTimelineAndPassesFilters() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		var event = new ProctorTimelineItem(12L, 82L, "A Student", "multiple_faces",
				Instant.parse("2026-12-27T03:00:00Z"), Instant.parse("2026-12-27T03:00:01Z"),
				null, java.util.Map.of("faceCount", 2.0), 1L);
		when(service.getTimeline(7L, 41L, 0, 25, "multiple_faces", 82L, true,
				Instant.parse("2026-12-27T02:00:00Z"), Instant.parse("2026-12-27T04:00:00Z")))
			.thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 25), 1));

		mvc.perform(get("/api/teacher/assignments/41/proctor-events")
					.param("page", "0")
					.param("size", "25")
					.param("eventType", "multiple_faces")
					.param("studentId", "82")
					.param("hasEvidence", "true")
					.param("from", "2026-12-27T02:00:00Z")
					.param("to", "2026-12-27T04:00:00Z")
					.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
				.andExpect(jsonPath("$.content[0].id").value(12))
				.andExpect(jsonPath("$.content[0].studentName").value("A Student"))
				.andExpect(jsonPath("$.content[0].evidenceCount").value(1))
				.andExpect(jsonPath("$.totalElements").value(1));

		verify(service).getTimeline(7L, 41L, 0, 25, "multiple_faces", 82L, true,
				Instant.parse("2026-12-27T02:00:00Z"), Instant.parse("2026-12-27T04:00:00Z"));
	}

	@Test
	void returnsSummaryForSelectedStudentWithoutNoStoreCache() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		when(service.getEventSummary(7L, 41L, 82L)).thenReturn(new TeacherProctorEventSummary(5L, 2L, List.of()));

		mvc.perform(get("/api/teacher/assignments/41/proctoring/summary")
					.param("studentId", "82")
					.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
				.andExpect(jsonPath("$.totalEventCount").value(5))
				.andExpect(jsonPath("$.totalEvidenceCount").value(2));

		verify(service).getEventSummary(7L, 41L, 82L);
	}

	@Test
	void capsPageSizeAtOneHundred() throws Exception {
		stubToken("teacher-token", "7", "teacher");

		mvc.perform(get("/api/teacher/assignments/41/proctor-events")
					.param("size", "101")
					.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(service);
	}
}
