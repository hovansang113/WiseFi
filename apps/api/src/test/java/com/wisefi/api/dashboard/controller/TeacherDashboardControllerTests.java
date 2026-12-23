package com.wisefi.api.dashboard.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.dashboard.dto.response.QuickStats;
import com.wisefi.api.dashboard.dto.response.InviteQrResponse;
import com.wisefi.api.dashboard.dto.response.TeacherDashboardClassSummary;
import com.wisefi.api.dashboard.dto.response.RecentAssignment;
import com.wisefi.api.dashboard.dto.response.TeacherDashboardResponse;
import com.wisefi.api.dashboard.dto.response.TeacherSummary;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeacherDashboardController.class)
@Import({SecurityConfig.class, TeacherDashboardControllerTests.WebSecurityTestConfig.class})
class TeacherDashboardControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}
	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private TeacherDashboardService dashboardService;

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
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.build();
		when(jwtDecoder.decode(rawToken)).thenReturn(jwt);
	}

	@Test
	void getDashboardReturnsTeacherSummaryClassesAndStats() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		var response = new TeacherDashboardResponse(
				new TeacherSummary(7L, "Nguyen An", "an@wisefi.vn", "NA"),
				new QuickStats(1, 5, 2),
				List.of(new RecentAssignment(
						101L, 10L, "ENG-10A", "Unit 4 Exam", "exam",
						5, "pending_review", Instant.parse("2026-12-21T07:00:00Z")
				)),
				List.of(new TeacherDashboardClassSummary(
						10L, "ENG-10A", "Tiếng Anh 10A", 5, 1,
						new BigDecimal("8.2"), 2, false
				))
		);
		when(dashboardService.getDashboard(7L)).thenReturn(Optional.of(response));

		mvc.perform(get("/api/teacher/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.teacher.fullName").value("Nguyen An"))
				.andExpect(jsonPath("$.teacher.initials").value("NA"))
				.andExpect(jsonPath("$.stats.activeClassCount").value(1))
				.andExpect(jsonPath("$.stats.pendingReviewCount").value(5))
				.andExpect(jsonPath("$.stats.gradedAssignmentCount").value(2))
				.andExpect(jsonPath("$.stats.totalStudentCount").doesNotExist())
				.andExpect(jsonPath("$.classes[0].displayCode").value("ENG-10A"))
				.andExpect(jsonPath("$.classes[0].studentCount").doesNotExist())
				.andExpect(jsonPath("$.classes[0].gradedAssignmentCount").value(2))
				.andExpect(jsonPath("$.recentAssignments[0].studentCount").doesNotExist())
				.andExpect(jsonPath("$.recentAssignments[0].submittedCount").doesNotExist())
				.andExpect(jsonPath("$.recentAssignments[0].readyCount").doesNotExist())
				.andExpect(jsonPath("$.recentAssignments[0].classroomDisplayCode").value("ENG-10A"))
				.andExpect(jsonPath("$.recentAssignments[0].title").value("Unit 4 Exam"));
	}

	@Test
	void getDashboardRejectsStudentRole() throws Exception {
		stubToken("student-token", "9", "student");

		mvc.perform(get("/api/teacher/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isForbidden());

		verifyNoInteractions(dashboardService);
	}

	@Test
	void getClassDetailReturnsNotFoundWhenMissingOrUnowned() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		when(dashboardService.getClassDetail(7L, 999L)).thenReturn(Optional.empty());

		mvc.perform(get("/api/teacher/classes/999")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isNotFound());
	}

	@Test
	void getClassInviteQrReturnsNoStoreQrForTeacherOwnedClass() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		when(dashboardService.getClassInviteQr(7L, 10L))
				.thenReturn(Optional.of(new InviteQrResponse("data:image/svg+xml;base64,abc")));

		mvc.perform(get("/api/teacher/classes/10/invite-qr")
					.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
				.andExpect(jsonPath("$.qrCodeDataUri").value("data:image/svg+xml;base64,abc"));
	}

	@Test
	void getClassInviteQrReturnsNotFoundForUnownedClass() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		when(dashboardService.getClassInviteQr(7L, 10L)).thenReturn(Optional.empty());

		mvc.perform(get("/api/teacher/classes/10/invite-qr")
					.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isNotFound());
	}
}
