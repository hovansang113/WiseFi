package com.wisefi.api.user.controller;

import java.time.Instant;

import com.wisefi.api.auth.security.SecurityConfig;
import com.wisefi.api.user.dto.request.UpdateProfileRequest;
import com.wisefi.api.user.dto.response.UserProfileResponse;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.user.service.UserProfileService;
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

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserProfileController.class)
@Import({SecurityConfig.class, UserProfileControllerTests.WebSecurityTestConfig.class})
class UserProfileControllerTests {
	@TestConfiguration
	@EnableWebSecurity
	static class WebSecurityTestConfig {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private UserProfileService profileService;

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
	void getProfileReturnsAuthenticatedUserProfile() throws Exception {
		stubToken("teacher-token", "7", "teacher");
		when(profileService.getProfile(7L))
				.thenReturn(new UserProfileResponse(7L, "Nguyen An", "an@wisefi.vn", "teacher"));

		mvc.perform(get("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(7))
				.andExpect(jsonPath("$.fullName").value("Nguyen An"))
				.andExpect(jsonPath("$.email").value("an@wisefi.vn"))
				.andExpect(jsonPath("$.role").value("teacher"));
	}

	@Test
	void getProfileRejectsUnauthenticatedRequest() throws Exception {
		mvc.perform(get("/api/users/me"))
				.andExpect(status().isUnauthorized());

		verifyNoInteractions(profileService);
	}

	@Test
	void updateProfileNormalizesAndReturnsUpdatedProfile() throws Exception {
		stubToken("student-token", "12", "student");
		when(profileService.updateProfile(eq(12L), any(UpdateProfileRequest.class)))
				.thenReturn(new UserProfileResponse(12L, "Tran Binh", "binh@wisefi.vn", "student"));

		mvc.perform(patch("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer student-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName": "  Tran Binh  "}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Tran Binh"))
				.andExpect(jsonPath("$.email").value("binh@wisefi.vn"));

		verify(profileService).updateProfile(12L, new UpdateProfileRequest("Tran Binh"));
	}

	@Test
	void changePasswordRejectsWeakNewPasswordWithInvalidFields() throws Exception {
		stubToken("teacher-token", "7", "teacher");

		mvc.perform(post("/api/users/me/password")
						.header(HttpHeaders.AUTHORIZATION, "Bearer teacher-token")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "currentPassword": "old valid passphrase",
								  "newPassword": "short",
								  "confirmPassword": "short"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.invalidFields", hasItem("newPassword")));

		verifyNoInteractions(profileService);
	}
}
