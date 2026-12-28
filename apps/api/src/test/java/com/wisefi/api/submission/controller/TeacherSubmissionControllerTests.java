package com.wisefi.api.submission.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.AssignmentInfo;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.ProctorAlert;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.StatusCounts;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.SubmissionItem;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse.Kpis;
import com.wisefi.api.submission.service.TeacherSubmissionService;
import com.wisefi.api.submission.service.TeacherExamReviewService;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeacherSubmissionController.class)
@Import({SecurityConfig.class, TeacherSubmissionControllerTests.WebSecurityTestConfig.class})
class TeacherSubmissionControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private TeacherSubmissionService submissionService;

	@MockitoBean
	private TeacherExamReviewService examReviews;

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
	void endpointsRequireTeacherRole() throws Exception {
		mvc.perform(get("/api/teacher/classes/101/submissions/overview"))
				.andExpect(status().isUnauthorized());

		stubToken("student-token", "7", "student");
		mvc.perform(get("/api/teacher/classes/101/assignments/501/submissions")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(submissionService);
	}

	@Test
	void overviewReturnsNoStoreAndPayload() throws Exception {
		stubToken("teacher-token", "10", "teacher");
		var overview = new TeacherSubmissionsOverviewResponse(
				new TeacherSubmissionsOverviewResponse.ClassroomInfo(101L, "ENG-10A", "English 10A", 34),
				new Kpis(1, 18, 28),
				List.of(),
				null);
		when(submissionService.getClassOverview(10L, 101L)).thenReturn(Optional.of(overview));

		mvc.perform(get("/api/teacher/classes/101/submissions/overview")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$.classroom.displayCode").value("ENG-10A"))
				.andExpect(jsonPath("$.kpis.activeExamSubmittedCount").value(18));
	}

	@Test
	void assignmentSubmissionsReturnsFilteredListAndHandlesNotFoundAndBadStatus() throws Exception {
		stubToken("teacher-token", "10", "teacher");
		var response = new AssignmentSubmissionsResponse(
				new AssignmentSubmissionsResponse.ClassroomInfo(101L, "ENG-10A", "English 10A", 34),
				new AssignmentInfo(501L, "Unit 4 Exam", "exam", 1800,
						Instant.parse("2026-12-20T08:00:00Z"), 2, 34),
				new StatusCounts(2, 0, 1, 1, 0),
				false,
				false,
				List.of(new SubmissionItem(
						9001L, 7L, "Hồ Văn Tiết", "HV-007", "submitted",
						Instant.parse("2026-12-20T09:09:00Z"),
						Instant.parse("2026-12-20T09:30:00Z"),
						"pending_review", new BigDecimal("8.5"), null,
						new ProctorAlert("warning", "Rời tab 4 giây", 1, 4, 0, 0))));
		when(submissionService.getAssignmentSubmissions(10L, 101L, 501L, "pending_review"))
				.thenReturn(Optional.of(response));
		when(submissionService.getAssignmentSubmissions(10L, 999L, 501L, "all"))
				.thenReturn(Optional.empty());
		when(submissionService.getAssignmentSubmissions(10L, 101L, 501L, "invalid"))
				.thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid submission status filter."));

		mvc.perform(get("/api/teacher/classes/101/assignments/501/submissions?status=pending_review")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$.counts.pendingReview").value(1))
				.andExpect(jsonPath("$.submissions[0].studentName").value("Hồ Văn Tiết"))
				.andExpect(jsonPath("$.submissions[0].proctorAlert.label").value("Rời tab 4 giây"));

		mvc.perform(get("/api/teacher/classes/999/assignments/501/submissions")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isNotFound());

		mvc.perform(get("/api/teacher/classes/101/assignments/501/submissions?status=invalid")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isBadRequest());
	}
}
