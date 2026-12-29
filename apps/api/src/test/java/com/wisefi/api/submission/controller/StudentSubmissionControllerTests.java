package com.wisefi.api.submission.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.submission.dto.response.StudentSubmissionStatusResponse;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse;
import com.wisefi.api.submission.service.StudentSubmissionService;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentSubmissionController.class)
@Import({SecurityConfig.class, StudentSubmissionControllerTests.WebSecurityTestConfig.class})
class StudentSubmissionControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private StudentSubmissionService submissionService;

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
	void submissionStatusRequiresStudentAuthentication() throws Exception {
		mvc.perform(get("/api/student/assignments/504/submission"))
				.andExpect(status().isUnauthorized());

		stubToken("teacher-token", "10", "teacher");
		mvc.perform(get("/api/student/assignments/504/submission")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(submissionService);
	}

	@Test
	void waitingSubmissionReturnsWaitingBannerWithoutDraftScore() throws Exception {
		stubToken("student-token", "7", "student");
		var pending = new StudentSubmissionStatusResponse(
				504L,
				102L,
				"IELTS-F1",
				"IELTS Foundation",
				"Lê Thanh Nam",
				"Mock Test Week 3",
				"exam",
				9003L,
				"submitted",
				"Successfully Submitted",
				"Waiting for teacher to review results",
				false,
				false,
				Instant.parse("2026-12-24T04:15:00Z"),
				Instant.parse("2026-12-24T04:30:00Z"),
				null,
				null,
				null,
				null,
				null,
				null,
				null,
				null,
				null
		);
		when(submissionService.getSubmissionStatus(7L, 504L)).thenReturn(Optional.of(pending));

		mvc.perform(get("/api/student/assignments/504/submission")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.headlineStatus").value("Successfully Submitted"))
				.andExpect(jsonPath("$.reviewStatusMessage").value("Waiting for teacher to review results"))
				.andExpect(jsonPath("$.correctAnswers").doesNotExist())
				.andExpect(jsonPath("$.publishedScore").isEmpty());
	}

	@Test
	void publishedSubmissionReturnsResultsAvailableAndDetails() throws Exception {
		stubToken("student-token", "7", "student");
		var published = new StudentSubmissionStatusResponse(
				502L,
				101L,
				"ENG-10A",
				"Tiếng Anh 10",
				"Đinh Thị Mừng",
				"Dream Volunteer Project",
				"practice",
				9001L,
				"results_available",
				"Results Available",
				"Teacher has reviewed and published your results.",
				false,
				true,
				Instant.parse("2026-12-23T09:00:00Z"),
				null,
				Instant.parse("2026-12-24T02:00:00Z"),
				new BigDecimal("8.5"),
				8,
				2,
				0,
				Map.of("q1", Map.of("feedback", "Well structured")),
				List.of(Map.of("topic", "Grammar")),
				null,
				Map.of("q1", "A")
		);
		when(submissionService.getSubmissionStatus(7L, 502L)).thenReturn(Optional.of(published));

		mvc.perform(get("/api/student/assignments/502/submission")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.headlineStatus").value("Results Available"))
				.andExpect(jsonPath("$.teacherApproved").value(true))
				.andExpect(jsonPath("$.correctAnswers.q1").value("A"))
				.andExpect(jsonPath("$.publishedScore").value(8.5));
	}

	@Test
	void weakTopicsRequiresStudentAuthAndReturnsWeaknesses() throws Exception {
		mvc.perform(get("/api/student/weak-topics"))
				.andExpect(status().isUnauthorized());

		stubToken("student-token", "7", "student");
		when(submissionService.getWeakTopics(7L)).thenReturn(new StudentWeakTopicsResponse(List.of(
				new StudentWeakTopicsResponse.WeakTopicItem(
						"Past Simple", 2, 0, "Nhầm thì quá khứ đơn.", "Ôn lại động từ bất quy tắc.",
						List.of(new StudentWeakTopicsResponse.QuestionReference(502L, "ENG-10A", "Exam final", List.of("q2")))))));

		mvc.perform(get("/api/student/weak-topics")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.weakTopics[0].topic").value("Past Simple"))
				.andExpect(jsonPath("$.weakTopics[0].incorrectCount").value(2));
	}
}
