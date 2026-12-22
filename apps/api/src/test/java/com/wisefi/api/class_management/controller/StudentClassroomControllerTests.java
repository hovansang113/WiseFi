package com.wisefi.api.class_management.controller;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.class_management.dto.response.JoinedClassroomResponse;
import com.wisefi.api.class_management.service.ClassroomJoinService;
import com.wisefi.api.class_management.service.ClassroomJoinService.JoinClassException;
import com.wisefi.api.class_management.service.ClassroomJoinService.JoinErrorCode;
import com.wisefi.api.user.repository.UserRepository;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentClassroomController.class)
@Import({SecurityConfig.class, StudentClassroomControllerTests.WebSecurityTestConfig.class})
class StudentClassroomControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private ClassroomJoinService joinService;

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
	void joinRequiresAuthentication() throws Exception {
		mvc.perform(post("/api/student/classes/join")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"K7M4P9Q2\"}"))
				.andExpect(status().isUnauthorized());
		verifyNoInteractions(joinService);
	}

	@Test
	void joinRejectsTeacherAccount() throws Exception {
		stubToken("teacher-token", "10", "teacher");

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"K7M4P9Q2\"}"))
				.andExpect(status().isForbidden());
		verifyNoInteractions(joinService);
	}

	@Test
	void joinReturnsCreatedClassroomWhenCodeIsValid() throws Exception {
		stubToken("student-token", "7", "student");
		when(joinService.joinByCode(7L, "K7M4P9Q2"))
				.thenReturn(new JoinedClassroomResponse(100L, "ENG-10A", "Tiếng Anh 10", "Dinh Thi Mung"));

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"K7M4P9Q2\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(100))
				.andExpect(jsonPath("$.code").value("ENG-10A"))
				.andExpect(jsonPath("$.name").value("Tiếng Anh 10"))
				.andExpect(jsonPath("$.teacherName").value("Dinh Thi Mung"));
	}

	@Test
	void joinMapsErrorCodesToStructuredProblemDetails() throws Exception {
		stubToken("student-token", "7", "student");
		when(joinService.joinByCode(7L, "NOTFOUND"))
				.thenThrow(new JoinClassException(JoinErrorCode.CODE_NOT_FOUND, "Class join code was not found."));
		when(joinService.joinByCode(7L, "DUPLICAT"))
				.thenThrow(new JoinClassException(JoinErrorCode.ALREADY_JOINED, "Student has already joined this classroom."));
		when(joinService.joinByCode(7L, "LOCKED01"))
				.thenThrow(new JoinClassException(JoinErrorCode.CLASS_LOCKED, "This classroom is locked."));
		when(joinService.joinByCode(7L, "BAD!"))
				.thenThrow(new JoinClassException(JoinErrorCode.INVALID_FORMAT, "Invalid format."));

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"NOTFOUND\"}"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.errorCode").value("CODE_NOT_FOUND"));

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"DUPLICAT\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errorCode").value("ALREADY_JOINED"));

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"LOCKED01\"}"))
				.andExpect(status().isGone())
				.andExpect(jsonPath("$.errorCode").value("CLASS_LOCKED"));

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"BAD!\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("INVALID_FORMAT"));
	}
}
