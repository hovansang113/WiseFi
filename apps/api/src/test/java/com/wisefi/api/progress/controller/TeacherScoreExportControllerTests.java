package com.wisefi.api.progress.controller;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.progress.dto.response.TeacherScoreExportSummaryResponse;
import com.wisefi.api.progress.service.TeacherScoreExportService;
import com.wisefi.api.progress.service.TeacherScoreExportService.ExportedFile;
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

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeacherScoreExportController.class)
@Import({SecurityConfig.class, TeacherScoreExportControllerTests.WebSecurityTestConfig.class})
class TeacherScoreExportControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private TeacherScoreExportService exportService;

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
	void exportRequiresAuthenticatedTeacher() throws Exception {
		mvc.perform(get("/api/teacher/classes/101/scores/export?format=csv"))
				.andExpect(status().isUnauthorized());

		stubToken("student-token", "7", "student");
		mvc.perform(get("/api/teacher/classes/101/scores/export?format=csv")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(exportService);
	}

	@Test
	void returnsSummaryAndExportedFileWithAttachmentHeaders() throws Exception {
		stubToken("teacher-token", "10", "teacher");
		when(exportService.getExportSummary(10L, 101L, 501L))
				.thenReturn(Optional.of(new TeacherScoreExportSummaryResponse(
						101L, "ENG-10A", "English 10A", 501L, "Unit 4 Exam", 28, 34)));
		when(exportService.exportScores(10L, 101L, 501L, "csv"))
				.thenReturn(Optional.of(new ExportedFile(
						"bang-diem-eng-10a.csv",
						"text/csv; charset=UTF-8",
						"\uFEFFHọ và tên\r\n".getBytes(StandardCharsets.UTF_8))));

		mvc.perform(get("/api/teacher/classes/101/scores/export/summary?assignmentId=501")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.approvedReleasedCount").value(28))
				.andExpect(jsonPath("$.totalSubmittedCount").value(34));

		mvc.perform(get("/api/teacher/classes/101/scores/export?assignmentId=501&format=csv")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
						containsString("bang-diem-eng-10a.csv")))
				.andExpect(content().contentType("text/csv; charset=UTF-8"));
	}
}
