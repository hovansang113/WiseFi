package com.wisefi.api.pre_exam.controller;

import java.time.Instant;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.pre_exam.dto.response.PreExamInfoResponse;
import com.wisefi.api.pre_exam.service.StudentPreExamService;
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

@WebMvcTest(StudentPreExamController.class)
@Import({SecurityConfig.class, StudentPreExamControllerTests.WebSecurityTestConfig.class})
class StudentPreExamControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private StudentPreExamService preExamService;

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
	void preExamRequiresAuthenticationAndStudentRole() throws Exception {
		mvc.perform(get("/api/student/assignments/501/pre-exam"))
				.andExpect(status().isUnauthorized());

		stubToken("teacher-token", "10", "teacher");
		mvc.perform(get("/api/student/assignments/501/pre-exam")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(preExamService);
	}

	@Test
	void preExamReturnsMetadataWithoutQuestionContent() throws Exception {
		stubToken("student-token", "7", "student");
		var response = new PreExamInfoResponse(
				501L,
				101L,
				"ENG-10A",
				"Tiếng Anh 10 - Lớp A",
				"Đinh Thị Mừng",
				"Unit 4 Exam",
				"exam",
				"not_started",
				1800,
				Instant.parse("2026-12-23T08:00:00Z"),
				null,
				Instant.parse("2026-12-26T14:00:00Z"),
				Instant.parse("2026-12-24T03:00:00Z"),
				false,
				120,
				150,
				true,
				true,
				true,
				null
		);
		when(preExamService.getPreExamInfo(7L, 501L)).thenReturn(Optional.of(response));

		mvc.perform(get("/api/student/assignments/501/pre-exam")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mode").value("exam"))
				.andExpect(jsonPath("$.durationSeconds").value(1800))
				.andExpect(jsonPath("$.wordCountMin").value(120))
				.andExpect(jsonPath("$.wordCountMax").value(150))
				.andExpect(jsonPath("$.cameraRequired").value(true))
				.andExpect(jsonPath("$.monitorTab").value(true))
				.andExpect(jsonPath("$.questions").doesNotExist());
	}

	@Test
	void preExamReturnsNotFoundWhenStudentIsNotEnrolled() throws Exception {
		stubToken("student-token", "7", "student");
		when(preExamService.getPreExamInfo(7L, 999L)).thenReturn(Optional.empty());

		mvc.perform(get("/api/student/assignments/999/pre-exam")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isNotFound());
	}
}
