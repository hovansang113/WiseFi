package com.wisefi.api.writing;

import java.security.SecureRandom;
import java.util.Base64;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.writing.repository.WritingDraftRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-writing-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:writing-draft-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
class WritingDraftIntegrationTests {
	private static final String PASSWORD = "sample test passphrase";

	@Autowired
	private RegistrationService registration;

	@Autowired
	private WritingDraftRepository writingDrafts;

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
	void studentCanSaveRestoreAndProtectDraftAgainstStaleUpdatesAndOtherStudents() throws Exception {
		var teacher = registration.register(new RegisterRequest("GV Nguyen", "teacher.writing@wisefi.vn", PASSWORD));
		var student1 = registration.register(new RegisterRequest("HS An", "student1.writing@wisefi.vn", PASSWORD));
		var student2 = registration.register(new RegisterRequest("HS Binh", "student2.writing@wisefi.vn", PASSWORD));

		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String teacherToken = login(teacher.email());
		String student1Token = login(student1.email());
		String student2Token = login(student2.email());

		String classJson = createClass(teacherToken, "ENG-10W · Writing Class");
		Number classroomId = JsonPath.read(classJson, "$.id");
		String joinCode = JsonPath.read(classJson, "$.joinCode");

		// Student 1 joins classroom; Student 2 does NOT join.
		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + joinCode + "\"}"))
				.andExpect(status().isCreated());

		// Seed an exam assignment fixture with both MULTIPLE_CHOICE and ESSAY questions
		Long assignmentId = transactions.execute(tx -> {
			entityManager.createNativeQuery(
					"INSERT INTO exams (id, owner_teacher_id) VALUES (1, :teacherId)")
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			entityManager.createNativeQuery(
					"INSERT INTO exam_versions (id, exam_id, version_no, title, instructions, questions, approved_by, approved_at) " +
							"VALUES (1, 1, 1, 'Weekend Essay', 'Follow the exam instructions.', " +
							"'[{\"id\":\"q1\",\"type\":\"MULTIPLE_CHOICE\",\"prompt\":\"Choose the best option.\",\"topic\":\"Grammar\",\"points\":1,\"options\":{\"A\":\"go\",\"B\":\"goes\"}}," +
							"{\"id\":\"q2\",\"type\":\"ESSAY\",\"prompt\":\"Write 50-100 words about your weekend.\",\"topic\":\"Writing\",\"points\":5,\"options\":{}}]', " +
							":teacherId, CURRENT_TIMESTAMP)")
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			entityManager.createNativeQuery(
					"INSERT INTO assignments (id, classroom_id, exam_version_id, assigned_by, mode, duration_seconds) " +
							"VALUES (100, :classroomId, 1, :teacherId, 'exam', 3000)")
					.setParameter("classroomId", classroomId.longValue())
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			return 100L;
		});

		// 1. Initial GET returns empty draft, actual teacher questions, and exam duration without word limits
		mvc.perform(get("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.draftId").isEmpty())
				.andExpect(jsonPath("$.content").value(""))
				.andExpect(jsonPath("$.wordCount").value(0))
				.andExpect(jsonPath("$.version").value(0))
				.andExpect(jsonPath("$.remainingSeconds").value(3000))
				.andExpect(jsonPath("$.assignment.title").value("Weekend Essay"))
				.andExpect(jsonPath("$.assignment.questions.length()").value(2))
				.andExpect(jsonPath("$.assignment.questions[0].type").value("MULTIPLE_CHOICE"))
				.andExpect(jsonPath("$.assignment.questions[1].type").value("ESSAY"))
				.andExpect(jsonPath("$.assignment.minWords").isEmpty())
				.andExpect(jsonPath("$.assignment.maxWords").isEmpty());

		// 1b. Starting attempt sets status = in_progress and initializes remainingSeconds = 3000
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/start")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("in_progress"))
				.andExpect(jsonPath("$.remainingSeconds").value(3000));

		// 2. First save creates draft and saves MC + Essay answers and updated remainingSeconds
		String firstSave = mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"First draft sentence.\",\"expectedVersion\":0,\"answers\":{\"q1\":\"A\",\"q2\":\"First draft sentence.\"},\"remainingSeconds\":2100}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.wordCount").value(3))
				.andExpect(jsonPath("$.remainingSeconds").value(2100))
				.andExpect(jsonPath("$.answers.q1").value("A"))
				.andExpect(jsonPath("$.savedAt").isNotEmpty())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Number v1 = JsonPath.read(firstSave, "$.version");

		// 2b. Pausing preserves remainingSeconds and resuming does NOT reset to 3000
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/pause")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"remainingSeconds\":2050}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.remainingSeconds").value(2050));

		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/start")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("in_progress"))
				.andExpect(jsonPath("$.remainingSeconds").value(2050))
				.andExpect(jsonPath("$.answers.q1").value("A"));

		// 3. Second save updates existing draft without creating duplicates
		String secondSave = mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"Updated draft with more words here.\",\"expectedVersion\":" + v1.longValue() + "}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.wordCount").value(6))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Number v2 = JsonPath.read(secondSave, "$.version");
		assertEquals(1, writingDrafts.count());

		// 4. Stale save with old version is rejected with 409 and does NOT overwrite newer draft
		mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"Stale content\",\"expectedVersion\":" + v1.longValue() + "}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errorCode").value("VERSION_CONFLICT"));

		// 5. Reloading draft restores latest content
		mvc.perform(get("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").value("Updated draft with more words here."))
				.andExpect(jsonPath("$.version").value(v2.longValue()));

		// 6. Unenrolled student 2 cannot access or modify student 1's assignment draft
		mvc.perform(get("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student2Token))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("ASSIGNMENT_FORBIDDEN"));

		// 7. Submitting attempt finalizes it and blocks further draft edits
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"timedOut\":true,\"remainingSeconds\":0}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("timed_out"))
				.andExpect(jsonPath("$.remainingSeconds").value(0))
				.andExpect(jsonPath("$.assignment.editable").value(false));

		mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"Edit after submit\",\"expectedVersion\":" + v2.longValue() + "}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errorCode").value("SUBMISSION_FINALIZED"));

		// 8. Independent assignment ID (before Teacher Assignment Creation is implemented) still persists cleanly
		mvc.perform(put("/api/student/assignments/9999/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"Standalone draft\",\"expectedVersion\":0}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.wordCount").value(2));
	}

	private String login(String email) throws Exception {
		String response = mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(response, "$.accessToken");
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
				.andReturn()
				.getResponse()
				.getContentAsString();
	}
}
