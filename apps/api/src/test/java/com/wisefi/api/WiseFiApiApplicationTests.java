package com.wisefi.api;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
		"spring.sql.init.schema-locations=classpath:auth-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
class WiseFiApiApplicationTests {
	private static final String PASSWORD = "sample test passphrase";

	@Autowired
	private RegistrationService registration;

	@Autowired
	private UserRepository users;

	@Autowired
	private ClassroomRepository classrooms;

	@Autowired
	private MockMvc mvc;

	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private TransactionTemplate transactions;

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
		assertThat(entityManager.createQuery(
						"select s.tokenHash from AuthSessionEntity s where s.userId = :id", String.class)
				.setParameter("id", account.id()).getResultList())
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
		transactions.executeWithoutResult(transaction -> entityManager
				.createQuery("update UserEntity u set u.status = 'disabled' where u.id = :id")
				.setParameter("id", account.id())
				.executeUpdate());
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

		transactions.executeWithoutResult(transaction -> entityManager
				.createQuery("""
						update AuthSessionEntity s
						set s.createdAt = :created, s.expiresAt = :expires
						where s.userId = :id
						""")
				.setParameter("created", now.minusSeconds(60))
				.setParameter("expires", now.minusSeconds(1))
				.setParameter("id", account.id())
				.executeUpdate());

		mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void portalLoginAndSessionVerificationRequireTheAccountsCurrentRole() throws Exception {
		String email = "portal@example.com";
		var account = registration.register(new RegisterRequest("Portal Account", email, PASSWORD));

		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(portalLoginBody(email, "teacher")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.accessToken").doesNotExist());
		assertThat(entityManager.createQuery("select count(s) from AuthSessionEntity s where s.userId = :id", Long.class)
				.setParameter("id", account.id()).getSingleResult()).isZero();

		String studentToken = login(email);
		mvc.perform(get("/api/auth/session/teacher")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/session/teacher").header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/auth/session/student").header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isNoContent());

		transactions.executeWithoutResult(transaction -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", account.id())
				.executeUpdate());
		mvc.perform(get("/api/auth/session/student").header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(portalLoginBody(email, "student")))
				.andExpect(status().isForbidden());

		String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content(portalLoginBody(email, "teacher")))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String teacherToken = JsonPath.read(response, "$.accessToken");
		mvc.perform(get("/api/auth/session/teacher").header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
				.andExpect(status().isNoContent());
	}

	@Test
	void classroomSummariesAreScopedToTeacherAndCountMembersThroughHibernate() {
		var firstTeacher = registration.register(new RegisterRequest("First Teacher", "first.teacher@example.com", PASSWORD));
		var secondTeacher = registration.register(new RegisterRequest("Second Teacher", "second.teacher@example.com", PASSWORD));
		var student = registration.register(new RegisterRequest("Class Student", "class.student@example.com", PASSWORD));
		transactions.executeWithoutResult(transaction -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id in (:first, :second)")
				.setParameter("first", firstTeacher.id())
				.setParameter("second", secondTeacher.id())
				.executeUpdate());

		var firstClass = classrooms.saveAndFlush(new ClassroomEntity(firstTeacher.id(), "First class", "English",
				"2026-2027", "Term 1", "flexible", "general", "first-class-code-hash"));
		classrooms.saveAndFlush(new ClassroomEntity(secondTeacher.id(), "Second class", "Math",
				"2026-2027", "Term 1", "flexible", "general", "second-class-code-hash"));
		transactions.executeWithoutResult(transaction -> entityManager.persist(new ClassroomMemberEntity(
				new ClassroomMemberId(firstClass.getId(), student.id()),
				entityManager.getReference(ClassroomEntity.class, firstClass.getId()),
				entityManager.getReference(UserEntity.class, student.id()))));
		assertThat(entityManager.createNativeQuery("select classroom_id from classroom_members").getResultList())
				.containsExactly(firstClass.getId());

		var firstSummaries = classrooms.findSummariesByTeacherId(firstTeacher.id());
		var secondSummaries = classrooms.findSummariesByTeacherId(secondTeacher.id());
		assertThat(firstSummaries).hasSize(1);
		assertThat(firstSummaries.getFirst().name()).isEqualTo("First class");
		assertThat(firstSummaries.getFirst().studentCount()).isEqualTo(1);
		assertThat(secondSummaries).hasSize(1);
		assertThat(secondSummaries.getFirst().name()).isEqualTo("Second class");
		assertThat(secondSummaries.getFirst().studentCount()).isZero();
	}

	@Test
	void teacherCanCreateClassAndReceivesAnEightCharacterCodeAndQr() throws Exception {
		var teacher = registration.register(new RegisterRequest("Class Teacher", "class.teacher@example.com", PASSWORD));
		transactions.executeWithoutResult(transaction -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String response = mvc.perform(post("/api/classes")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + login(teacher.email()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "name": "English 7A",
						  "subjectLevel": "English",
						  "academicYear": "2026-2027",
						  "term": "Term 1",
						  "submissionRule": "flexible",
						  "defaultRubric": "general"
						}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("English 7A"))
				.andReturn().getResponse().getContentAsString();

		String joinCode = JsonPath.read(response, "$.joinCode");
		String inviteUrl = JsonPath.read(response, "$.inviteUrl");
		String qrCodeDataUri = JsonPath.read(response, "$.qrCodeDataUri");
		assertThat(joinCode).matches("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}");
		assertThat(inviteUrl).endsWith("/join?code=" + joinCode);
		assertThat(qrCodeDataUri).startsWith("data:image/svg+xml;base64,");
		assertThat(classrooms.findSummariesByTeacherId(teacher.id()))
				.singleElement().satisfies(summary -> assertThat(summary.name()).isEqualTo("English 7A"));
	}

	@Test
	void studentCannotCreateClassThroughTheApi() throws Exception {
		String email = "student.class-create@example.com";
		registration.register(new RegisterRequest("Class Student", email, PASSWORD));
		String studentToken = login(email);

		mvc.perform(post("/api/classes")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"English 7A","subjectLevel":"English","academicYear":"2026-2027","term":"Term 1","submissionRule":"flexible","defaultRubric":"general"}
						"""))
				.andExpect(status().isForbidden());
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

	private static String portalLoginBody(String email, String portal) {
		return """
				{"email":"%s","password":"%s","portal":"%s"}
				""".formatted(email, PASSWORD, portal);
	}
}
