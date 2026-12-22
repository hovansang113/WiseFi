package com.wisefi.api.dashboard.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.dashboard.dto.response.StudentAssignmentItem;
import com.wisefi.api.dashboard.dto.response.StudentClassDetailResponse;
import com.wisefi.api.dashboard.dto.response.StudentClassroomSummary;
import com.wisefi.api.dashboard.dto.response.StudentDashboardResponse;
import com.wisefi.api.dashboard.dto.response.StudentSummary;
import com.wisefi.api.dashboard.service.StudentDashboardService;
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

@WebMvcTest(StudentDashboardController.class)
@Import({SecurityConfig.class, StudentDashboardControllerTests.WebSecurityTestConfig.class})
class StudentDashboardControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private StudentDashboardService dashboardService;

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
	void dashboardRequiresAuthentication() throws Exception {
		mvc.perform(get("/api/student/dashboard"))
				.andExpect(status().isUnauthorized());
		verifyNoInteractions(dashboardService);
	}

	@Test
	void dashboardRejectsTeacherAccount() throws Exception {
		stubToken("teacher-token", "10", "teacher");

		mvc.perform(get("/api/student/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(dashboardService);
	}

	@Test
	void dashboardReturnsEmptyClassesForNewStudent() throws Exception {
		stubToken("student-token", "7", "student");
		var response = new StudentDashboardResponse(
				new StudentSummary(7L, "Ho Van Tiet", "tiet@student.wisefi.vn", "HT"),
				List.of(),
				List.of()
		);
		when(dashboardService.getDashboard(7L)).thenReturn(Optional.of(response));

		mvc.perform(get("/api/student/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.student.fullName").value("Ho Van Tiet"))
				.andExpect(jsonPath("$.classes").isEmpty())
				.andExpect(jsonPath("$.recentAssignments").isEmpty());
	}

	@Test
	void dashboardReturnsEnrolledClassesAndStatuses() throws Exception {
		stubToken("student-token", "7", "student");
		var cls = new StudentClassroomSummary(
				100L, "ENG-10A", "Tieng Anh 10 - Lop A", "Dinh Thi Mung", 2, 1, new BigDecimal("8.5"), true);
		var a1 = new StudentAssignmentItem(
				1L, 100L, "ENG-10A", "Tieng Anh 10 - Lop A", "Unit 4 Exam", "exam", 1800,
				"not_started", null, null, Instant.parse("2026-12-10T08:00:00Z"));
		var a2 = new StudentAssignmentItem(
				2L, 100L, "ENG-10A", "Tieng Anh 10 - Lop A", "Dream Job Essay", "practice", null,
				"results_available", 204L, new BigDecimal("8.5"), Instant.parse("2026-12-07T08:00:00Z"));
		var response = new StudentDashboardResponse(
				new StudentSummary(7L, "Ho Van Tiet", "tiet@student.wisefi.vn", "HT"),
				List.of(cls),
				List.of(a1, a2)
		);
		when(dashboardService.getDashboard(7L)).thenReturn(Optional.of(response));

		mvc.perform(get("/api/student/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.classes[0].code").value("ENG-10A"))
				.andExpect(jsonPath("$.recentAssignments[0].status").value("not_started"))
				.andExpect(jsonPath("$.recentAssignments[1].status").value("results_available"))
				.andExpect(jsonPath("$.recentAssignments[1].score").value(8.5));
	}

	@Test
	void classDetailReturnsNotFoundWhenStudentNotEnrolled() throws Exception {
		stubToken("student-token", "7", "student");
		when(dashboardService.getClassDetail(7L, 999L)).thenReturn(Optional.empty());

		mvc.perform(get("/api/student/classes/999")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isNotFound());
	}

	@Test
	void classDetailReturnsClassAndAssignmentsWhenEnrolled() throws Exception {
		stubToken("student-token", "7", "student");
		var cls = new StudentClassroomSummary(
				100L, "ENG-10A", "Tieng Anh 10 - Lop A", "Dinh Thi Mung", 1, 1, null, true);
		var a1 = new StudentAssignmentItem(
				1L, 100L, "ENG-10A", "Tieng Anh 10 - Lop A", "Unit 4 Exam", "exam", 1800,
				"not_started", null, null, Instant.parse("2026-12-10T08:00:00Z"));
		when(dashboardService.getClassDetail(7L, 100L))
				.thenReturn(Optional.of(new StudentClassDetailResponse(cls, List.of(a1))));

		mvc.perform(get("/api/student/classes/100")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.classroom.code").value("ENG-10A"))
				.andExpect(jsonPath("$.assignments[0].status").value("not_started"));
	}
}
