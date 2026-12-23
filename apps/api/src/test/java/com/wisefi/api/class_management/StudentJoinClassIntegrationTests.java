package com.wisefi.api.class_management;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-join-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:student-join-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
class StudentJoinClassIntegrationTests {
	private static final String PASSWORD = "sample test passphrase";

	@Autowired
	private RegistrationService registration;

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
	void studentCanJoinMultipleClassesSeeThemOnDashboardAndReceiveClearEdgeCaseErrors() throws Exception {
		var teacher = registration.register(new RegisterRequest("GV Dinh Thi Mung", "teacher.join@wisefi.vn", PASSWORD));
		var student = registration.register(new RegisterRequest("HS Ho Van Tiet", "student.join@wisefi.vn", PASSWORD));
		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String teacherToken = login(teacher.email());
		String studentToken = login(student.email());

		String classOneJson = createClass(teacherToken, "ENG-10A · Tiếng Anh 10");
		String classTwoJson = createClass(teacherToken, "IELTS-F1 · IELTS Foundation");
		String lockedClassJson = createClass(teacherToken, "TOEIC-B1 · TOEIC Locked");

		String codeOne = JsonPath.read(classOneJson, "$.joinCode");
		String codeTwo = JsonPath.read(classTwoJson, "$.joinCode");
		String lockedCode = JsonPath.read(lockedClassJson, "$.joinCode");
		Number lockedClassId = JsonPath.read(lockedClassJson, "$.id");

		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update ClassroomEntity c set c.archivedAt = :now where c.id = :id")
				.setParameter("now", Instant.now())
				.setParameter("id", lockedClassId.longValue())
				.executeUpdate());

		// Join class 1 (with lowercase + surrounding spaces)
		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"  " + codeOne.toLowerCase() + "  \"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.code").value("ENG-10A"))
				.andExpect(jsonPath("$.name").value("Tiếng Anh 10"))
				.andExpect(jsonPath("$.teacherName").value("GV Dinh Thi Mung"));

		// Join class 2 consecutively
		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + codeTwo + "\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.code").value("IELTS-F1"));

		// Duplicate join -> 409 ALREADY_JOINED
		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + codeOne + "\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errorCode").value("ALREADY_JOINED"));

		// Locked/archived class -> 410 CLASS_LOCKED
		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + lockedCode + "\"}"))
				.andExpect(status().isGone())
				.andExpect(jsonPath("$.errorCode").value("CLASS_LOCKED"));

		// Non-existent code -> 404 CODE_NOT_FOUND
		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"ZZZZ9999\"}"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.errorCode").value("CODE_NOT_FOUND"));

		// Verify student dashboard immediately lists both joined classes
		mvc.perform(get("/api/student/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.classes.length()").value(2));
	}

	@Test
	void concurrentJoinRequestsProduceOneCreatedAndOneConflictWithoutTransactionErrors() throws Exception {
		var teacher = registration.register(new RegisterRequest("GV Concurrent", "teacher.race@wisefi.vn", PASSWORD));
		var student = registration.register(new RegisterRequest("HS Concurrent", "student.race@wisefi.vn", PASSWORD));
		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String teacherToken = login(teacher.email());
		String studentToken = login(student.email());
		String createdClassJson = createClass(teacherToken, "ENG-RACE · Concurrent Class");
		String joinCode = JsonPath.read(createdClassJson, "$.joinCode");

		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		try {
			Future<Integer> first = pool.submit(() -> {
				ready.countDown();
				start.await(5, TimeUnit.SECONDS);
				return mvc.perform(post("/api/student/classes/join")
								.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
								.contentType(MediaType.APPLICATION_JSON)
								.content("{\"code\":\"" + joinCode + "\"}"))
						.andReturn().getResponse().getStatus();
			});
			Future<Integer> second = pool.submit(() -> {
				ready.countDown();
				start.await(5, TimeUnit.SECONDS);
				return mvc.perform(post("/api/student/classes/join")
								.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
								.contentType(MediaType.APPLICATION_JSON)
								.content("{\"code\":\"" + joinCode + "\"}"))
						.andReturn().getResponse().getStatus();
			});

			ready.await(5, TimeUnit.SECONDS);
			start.countDown();

			List<Integer> statuses = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
			org.junit.jupiter.api.Assertions.assertTrue(
					statuses.contains(201) && statuses.contains(409),
					"Expected one 201 and one 409, got: " + statuses);
		} finally {
			pool.shutdownNow();
		}
	}

	private String createClass(String teacherToken, String name) throws Exception {
		return mvc.perform(post("/api/classes")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "%s",
								  "subjectLevel": "English",
								  "academicYear": "2026-2027",
								  "term": "Học kỳ 1",
								  "submissionRule": "flexible",
								  "defaultRubric": "general"
								}
								""".formatted(name)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
	}

	private String login(String email) throws Exception {
		String response = mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(response, "$.accessToken");
	}
}
