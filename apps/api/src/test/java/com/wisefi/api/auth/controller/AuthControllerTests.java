package com.wisefi.api.auth.controller;

import java.sql.SQLException;

import com.wisefi.api.auth.security.PasswordConfig;
import com.wisefi.api.auth.service.AuthSessionService;
import com.wisefi.api.auth.service.LoginService;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RegistrationService.class, PasswordConfig.class})
class AuthControllerTests {
	private static final String REGISTER_URL = "/api/auth/register";
	private static final String EMAIL = "student@example.com";
	private static final String PASSWORD = "sample test passphrase";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private UserRepository users;

	@MockitoBean
	private LoginService loginService;

	@MockitoBean
	private AuthSessionService sessions;

	@Test
	void registerNormalizesInputHashesPasswordAndAssignsStudentRole() throws Exception {
		when(users.saveAndFlush(any(UserEntity.class))).thenAnswer(invocation -> {
			UserEntity account = invocation.getArgument(0);
			ReflectionTestUtils.setField(account, "id", 42L);
			return account;
		});

		mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
				{
				  "fullName": "  An Nguyen  ",
				  "email": "  Student@Example.COM  ",
				  "password": "sample test passphrase",
				  "role": "teacher"
				}
				"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(42))
				.andExpect(jsonPath("$.fullName").value("An Nguyen"))
				.andExpect(jsonPath("$.email").value(EMAIL))
				.andExpect(jsonPath("$.role").value("student"))
				.andExpect(jsonPath("$.password").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist());

		var account = ArgumentCaptor.forClass(UserEntity.class);
		verify(users).saveAndFlush(account.capture());
		assertThat(account.getValue().getPasswordHash()).startsWith("$argon2id$");
		assertThat(passwordEncoder.matches(PASSWORD, account.getValue().getPasswordHash())).isTrue();
	}

	@Test
	void registerRejectsInvalidInputBeforeWriting() throws Exception {
		mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
				{"fullName":"  ","email":"invalid-email","password":"short"}
				"""))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.invalidFields").value(hasItems("fullName", "email", "password")));

		verifyNoInteractions(users);
	}

	@Test
	void registerReturnsConflictWhenDatabaseRejectsDuplicateEmail() throws Exception {
		var violation = new ConstraintViolationException(
				"Simulated duplicate email", new SQLException("Duplicate entry", "23000", 1062),
				ConstraintViolationException.ConstraintKind.UNIQUE, "users.email");
		when(users.saveAndFlush(any(UserEntity.class)))
				.thenThrow(new DataIntegrityViolationException("Failed to insert user", violation));

		mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
				{"fullName":"An Nguyen","email":"student@example.com","password":"sample test passphrase"}
				"""))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Email is already registered."));
	}

	@Test
	void registerReturnsProblemDetailsForMalformedJson() throws Exception {
		mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("{"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(400));

		verifyNoInteractions(users);
	}

	@Test
	void registerReturnsGenericProblemDetailsForAnUnexpectedError() throws Exception {
		var violation = new ConstraintViolationException(
				"Simulated check failure", new SQLException("Check constraint was violated", "HY000", 3819),
				ConstraintViolationException.ConstraintKind.CHECK, "users_chk_1");
		when(users.saveAndFlush(any(UserEntity.class)))
				.thenThrow(new DataIntegrityViolationException("Internal repository failure", violation));

		mvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
				{"fullName":"An Nguyen","email":"student@example.com","password":"sample test passphrase"}
				"""))
				.andExpect(status().isInternalServerError())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
				.andExpect(jsonPath("$.trace").doesNotExist());
	}
}
