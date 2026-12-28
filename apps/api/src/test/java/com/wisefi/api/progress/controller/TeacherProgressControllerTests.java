package com.wisefi.api.progress.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.AssignmentTrendItem;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.ClassroomInfo;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.ComponentScore;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.Kpis;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.SelectedAssignment;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.StudentProgressItem;
import com.wisefi.api.progress.service.TeacherProgressService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeacherProgressController.class)
@Import({SecurityConfig.class, TeacherProgressControllerTests.WebSecurityTestConfig.class})
class TeacherProgressControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private TeacherProgressService progressService;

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
	void endpointRequiresAuthenticatedTeacher() throws Exception {
		mvc.perform(get("/api/teacher/classes/101/progress"))
				.andExpect(status().isUnauthorized());

		stubToken("student-token", "7", "student");
		mvc.perform(get("/api/teacher/classes/101/progress")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(progressService);
	}

	@Test
	void returnsProgressPayloadWithNoStoreCacheControl() throws Exception {
		stubToken("teacher-token", "10", "teacher");
		var response = new TeacherClassProgressResponse(
				new ClassroomInfo(101L, "ENG-10A", "English 10A", 34),
				new Kpis(new BigDecimal("7.9"), 4, 1),
				List.of(new AssignmentTrendItem(
						501L, "Unit 4 Exam", "exam", Instant.parse("2026-12-20T08:00:00Z"),
						30, new BigDecimal("8.0"), true, new BigDecimal("0.2"))),
				new SelectedAssignment(501L, "Unit 4 Exam", "exam", 34, 4),
				List.of(new StudentProgressItem(
						7L, "Hồ Văn Tiết", "HV-007", "submitted",
						new BigDecimal("8.0"), new BigDecimal("0.5"),
						List.of(new ComponentScore("Reading", 4, 5)),
						"viewed", Instant.parse("2026-12-21T09:00:00Z"),
						List.of("Grammar"), 1, 1, 2, 3, false)));
		when(progressService.getClassProgress(10L, 101L, 501L, "struggling", "score_asc"))
				.thenReturn(Optional.of(response));
		when(progressService.getClassProgress(10L, 999L, null, "all", "default"))
				.thenReturn(Optional.empty());

		mvc.perform(get("/api/teacher/classes/101/progress?assignmentId=501&filter=struggling&sort=score_asc")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$.classroom.displayCode").value("ENG-10A"))
				.andExpect(jsonPath("$.kpis.strugglingStudentCount").value(4))
				.andExpect(jsonPath("$.assignments[0].title").value("Unit 4 Exam"))
				.andExpect(jsonPath("$.selectedAssignment.id").value(501))
				.andExpect(jsonPath("$.students[0].studentName").value("Hồ Văn Tiết"))
				.andExpect(jsonPath("$.students[0].componentScores[0].label").value("Reading"))
				.andExpect(jsonPath("$.students[0].viewedStatus").value("viewed"));

		mvc.perform(get("/api/teacher/classes/999/progress")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isNotFound());
	}

	@Test
	void onlyGetMethodIsExposed() throws Exception {
		stubToken("teacher-token", "10", "teacher");

		mvc.perform(post("/api/teacher/classes/101/progress")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isMethodNotAllowed());
		mvc.perform(put("/api/teacher/classes/101/progress")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isMethodNotAllowed());
		mvc.perform(patch("/api/teacher/classes/101/progress")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isMethodNotAllowed());
		verifyNoInteractions(progressService);
	}
}
