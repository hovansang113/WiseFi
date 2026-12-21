package com.wisefi.api.dashboard;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.common.error.GlobalExceptionHandler;
import com.wisefi.api.dashboard.dto.ClassroomSummary;
import com.wisefi.api.dashboard.dto.QuickStats;
import com.wisefi.api.dashboard.dto.RecentAssignment;
import com.wisefi.api.dashboard.dto.TeacherDashboardResponse;
import com.wisefi.api.dashboard.dto.TeacherSummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TeacherDashboardControllerTests {
	private TeacherDashboardService dashboardService;
	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		dashboardService = mock(TeacherDashboardService.class);
		mvc = MockMvcBuilders.standaloneSetup(new TeacherDashboardController(dashboardService))
				.setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@AfterEach
	void clearSecurityContext() {
		SecurityContextHolder.clearContext();
	}

	private static void authenticateAs(String subject, String role) {
		Jwt token = Jwt.withTokenValue("test-token")
				.header("alg", "HS256")
				.subject(subject)
				.claim("role", role)
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(3600))
				.build();
		SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
	}

	@Test
	void getDashboardReturnsTeacherSummaryClassesAndStats() throws Exception {
		authenticateAs("7", "teacher");
		var response = new TeacherDashboardResponse(
				new TeacherSummary(7L, "Nguyen An", "an@wisefi.vn", "NA"),
				new QuickStats(1, 34, 5, 2),
				List.of(new RecentAssignment(
						101L, 10L, "ENG-10A", "Unit 4 Exam", "exam",
						18, 34, 5, "pending_review", Instant.parse("2026-12-21T07:00:00Z")
				)),
				List.of(new ClassroomSummary(
						10L, "ENG-10A", "Tiếng Anh 10A", 34, 5, 1,
						new BigDecimal("8.2"), 2, false
				))
		);
		when(dashboardService.getDashboard(7L)).thenReturn(Optional.of(response));

		mvc.perform(get("/api/teacher/dashboard"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.teacher.fullName").value("Nguyen An"))
				.andExpect(jsonPath("$.teacher.initials").value("NA"))
				.andExpect(jsonPath("$.stats.activeClassCount").value(1))
				.andExpect(jsonPath("$.stats.pendingReviewCount").value(5))
				.andExpect(jsonPath("$.classes[0].code").value("ENG-10A"))
				.andExpect(jsonPath("$.recentAssignments[0].title").value("Unit 4 Exam"));
	}

	@Test
	void getDashboardRejectsStudentRole() throws Exception {
		authenticateAs("9", "student");

		mvc.perform(get("/api/teacher/dashboard"))
				.andExpect(status().isForbidden());

		verifyNoInteractions(dashboardService);
	}

	@Test
	void getClassDetailReturnsNotFoundWhenMissingOrUnowned() throws Exception {
		authenticateAs("7", "teacher");
		when(dashboardService.getClassDetail(7L, 999L)).thenReturn(Optional.empty());

		mvc.perform(get("/api/teacher/classes/999"))
				.andExpect(status().isNotFound());
	}
}
