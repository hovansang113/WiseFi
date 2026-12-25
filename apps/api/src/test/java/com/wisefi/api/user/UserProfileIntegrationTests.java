package com.wisefi.api.user;

import java.security.SecureRandom;
import java.util.Base64;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-profile-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:auth-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
class UserProfileIntegrationTests {
	private static final String INITIAL_PASSWORD = "initial secure passphrase";
	private static final String NEW_PASSWORD = "updated secure passphrase";

	@Autowired
	private RegistrationService registration;

	@Autowired
	private UserRepository users;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private MockMvc mvc;

	@DynamicPropertySource
	static void configureJwtSecret(DynamicPropertyRegistry registry) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		String encoded = Base64.getEncoder().encodeToString(key);
		registry.add("wisefi.jwt.secret", () -> encoded);
	}

	@Test
	void profileViewEditAndPasswordChangeHashAndRevokeActiveSessions() throws Exception {
		String email = "profile-flow@wisefi.vn";
		registration.register(new RegisterRequest("Nguyen Van A", email, INITIAL_PASSWORD));
		String token = loginAndGetToken(email, INITIAL_PASSWORD);

		// AC1: View profile returns read-only email, fullName, role
		mvc.perform(get("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.fullName").value("Nguyen Van A"))
				.andExpect(jsonPath("$.role").value("student"));

		// Edit fullName (email remains read-only)
		mvc.perform(patch("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName": "  Nguyen Van B  "}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Nguyen Van B"))
				.andExpect(jsonPath("$.email").value(email));

		// AC2: Change password succeeds -> hashes with Argon2id (AC4) and revokes existing session
		mvc.perform(post("/api/users/me/password")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "currentPassword": "%s",
								  "newPassword": "%s",
								  "confirmPassword": "%s"
								}
								""".formatted(INITIAL_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isNoContent());

		// AC4: Verify stored password is Argon2id hash and never plaintext
		UserEntity updated = users.findByEmail(email).orElseThrow();
		assertThat(updated.getPasswordHash()).startsWith("$argon2id$");
		assertThat(updated.getPasswordHash()).doesNotContain(NEW_PASSWORD);
		assertThat(passwordEncoder.matches(NEW_PASSWORD, updated.getPasswordHash())).isTrue();

		// AC2: Old JWT is immediately revoked and rejected
		mvc.perform(get("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized());

		// Old password can no longer log in; new password works
		mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email": "%s", "password": "%s", "portal": "student"}
								""".formatted(email, INITIAL_PASSWORD)))
				.andExpect(status().isUnauthorized());

		String freshToken = loginAndGetToken(email, NEW_PASSWORD);
		mvc.perform(get("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + freshToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Nguyen Van B"));
	}

	@Test
	void changePasswordBlocksWrongCurrentPasswordAndMismatchWithoutUpdatingHash() throws Exception {
		String email = "profile-errors@wisefi.vn";
		registration.register(new RegisterRequest("Le Thi C", email, INITIAL_PASSWORD));
		String originalHash = users.findByEmail(email).orElseThrow().getPasswordHash();
		String token = loginAndGetToken(email, INITIAL_PASSWORD);

		// AC3: Incorrect current password
		mvc.perform(post("/api/users/me/password")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "currentPassword": "wrong current passphrase",
								  "newPassword": "%s",
								  "confirmPassword": "%s"
								}
								""".formatted(NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.invalidFields", hasItem("currentPassword")))
				.andExpect(jsonPath("$.fieldErrors.currentPassword").value("CURRENT_PASSWORD_INCORRECT"));

		// AC3: Confirmation mismatch
		mvc.perform(post("/api/users/me/password")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "currentPassword": "%s",
								  "newPassword": "%s",
								  "confirmPassword": "different secure passphrase"
								}
								""".formatted(INITIAL_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.invalidFields", hasItem("confirmPassword")))
				.andExpect(jsonPath("$.fieldErrors.confirmPassword").value("PASSWORD_CONFIRMATION_MISMATCH"));

		// Verify stored hash was not modified
		assertThat(users.findByEmail(email).orElseThrow().getPasswordHash()).isEqualTo(originalHash);
	}

	private String loginAndGetToken(String email, String password) throws Exception {
		String body = mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email": "%s", "password": "%s", "portal": "student"}
								""".formatted(email, password)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}
}
