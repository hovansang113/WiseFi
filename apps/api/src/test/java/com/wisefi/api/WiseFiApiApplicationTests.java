package com.wisefi.api;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.RegistrationService;
import com.wisefi.api.auth.dto.RegisterRequest;
import com.wisefi.api.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:auth-test-schema.sql"
})
@AutoConfigureMockMvc
class WiseFiApiApplicationTests {
	private static final String PASSWORD = "sample test passphrase";

	@Autowired
	private RegistrationService registration;

	@Autowired
	private UserRepository users;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcClient jdbc;

	@DynamicPropertySource
	static void jwtSecret(DynamicPropertyRegistry properties) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		properties.add("wisefi.jwt.secret", () -> Base64.getEncoder().encodeToString(key));
	}

	@Test
	void registrationPersistsAccountAndRejectsDuplicateEmail() {
		var request = new RegisterRequest("An Nguyen", "jpa@example.com", "sample test passphrase");
		var response = registration.register(request);

		var account = users.findById(response.id()).orElseThrow();
		assertThat(account.getEmail()).isEqualTo(request.email());
		assertThat(account.getPasswordHash()).startsWith("$argon2id$");
		assertThat(account.getRole()).isEqualTo("student");
		assertThat(account.getStatus()).isEqualTo("active");
		assertThat(account.getCreatedAt()).isNotNull();

		assertThatExceptionOfType(ResponseStatusException.class)
				.isThrownBy(() -> registration.register(request))
				.satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void loginAndLogoutRevokeOnlyTheCurrentSession() throws Exception {
		String email = "session@example.com";
		var account = registration.register(new RegisterRequest("An Nguyen", email, PASSWORD));

		String first = login("  SESSION@Example.COM  ");
		String second = login(email);
		assertThat(second).isNotEqualTo(first);
		assertThat(jdbc.sql("select token_hash from auth_sessions where user_id = :id")
				.param("id", account.id()).query(String.class).list())
				.hasSize(2)
				.allSatisfy(hash -> assertThat(hash).matches("[0-9a-f]{64}"));

		mvc.perform(post("/api/auth/logout")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + first))
				.andExpect(status().isNoContent());
		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + first))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + second))
				.andExpect(status().isNoContent());
	}

	@Test
	void loginRejectsWrongPasswordUnknownEmailAndDisabledAccount() throws Exception {
		String email = "disabled@example.com";
		var account = registration.register(new RegisterRequest("Disabled", email, PASSWORD));
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email, "wrong password")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Invalid email or password."));
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(loginBody("missing@example.com", PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Invalid email or password."));

		String token = login(email);
		jdbc.sql("update users set status = 'disabled' where id = :id").param("id", account.id()).update();
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email, PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Invalid email or password."));
		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void anExpiredSessionCannotAuthenticateAnOtherwiseValidJwt() throws Exception {
		String email = "expired@example.com";
		var account = registration.register(new RegisterRequest("Expired Session", email, PASSWORD));
		String token = login(email);
		Instant now = Instant.now();

		jdbc.sql("update auth_sessions set created_at = :created, expires_at = :expires where user_id = :id")
				.param("created", now.minusSeconds(60))
				.param("expires", now.minusSeconds(1))
				.param("id", account.id())
				.update();

		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	private String login(String email) throws Exception {
		String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email, PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(86_400))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(response, "$.accessToken");
	}

	private static String loginBody(String email, String password) {
		return """
				{"email":"%s","password":"%s"}
				""".formatted(email, password);
	}
}
