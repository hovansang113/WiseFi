package com.wisefi.api.notification;

import java.security.SecureRandom;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.notification.service.DeadlineReminderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-notifications-e2e",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:writing-draft-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"wisefi.attempt-expiration-poll-ms=3600000",
		"wisefi.grading.poll-ms=3600000"
})
@AutoConfigureMockMvc
class NotificationFlowIntegrationTests {
	private static final String PASSWORD = "sample test passphrase";

	@Autowired
	private RegistrationService registration;

	@Autowired
	private DeadlineReminderService deadlineReminderService;

	@MockitoBean
	private GroqFeedbackClient groqFeedbackClient;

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
	void endToEndFlowCoversAssignmentCreatedDeadlineDeduplicationAiBatchReadyResultsReadyAndReadActions() throws Exception {
		var teacher = registration.register(new RegisterRequest("Đinh Thị Mừng", "teacher.us30@wisefi.vn", PASSWORD));
		var student1 = registration.register(new RegisterRequest("Hồ Văn Tiết", "student1.us30@wisefi.vn", PASSWORD));
		var student2 = registration.register(new RegisterRequest("Lê Minh An", "student2.us30@wisefi.vn", PASSWORD));

		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String teacherToken = login(teacher.email());
		String student1Token = login(student1.email());
		String student2Token = login(student2.email());

		// Teacher creates classroom and both students join
		String classJson = mvc.perform(post("/api/classes")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "ENG-10A · Tiếng Anh 10",
								  "subjectLevel": "English 10",
								  "academicYear": "2026-2027",
								  "term": "HK1",
								  "submissionRule": "flexible",
								  "defaultRubric": "general"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long classroomId = ((Number) JsonPath.read(classJson, "$.id")).longValue();
		String joinCode = JsonPath.read(classJson, "$.joinCode");

		for (String token : List.of(student1Token, student2Token)) {
			mvc.perform(post("/api/student/classes/join")
							.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"code\":\"" + joinCode + "\"}"))
					.andExpect(status().isCreated());
		}

		// Seed an approved objective exam version owned by the teacher
		long versionId = transactions.execute(tx -> {
			entityManager.createNativeQuery("INSERT INTO exams (owner_teacher_id) VALUES (:tid)")
					.setParameter("tid", teacher.id())
					.executeUpdate();
			Number examId = (Number) entityManager.createNativeQuery("SELECT MAX(id) FROM exams").getSingleResult();
			entityManager.createNativeQuery("""
					INSERT INTO exam_versions (exam_id, version_no, title, instructions, questions, answer_key, approved_by, approved_at)
					VALUES (:examId, 1, 'Unit 4 Final Exam', 'Choose the correct option.',
					        '[{"id":"q1","type":"MULTIPLE_CHOICE","prompt":"Select A","topic":"Grammar","points":10,"options":{"A":"Correct","B":"Wrong"}}]',
					        '{"q1":"A"}', :tid, CURRENT_TIMESTAMP)
					""")
					.setParameter("examId", examId.longValue())
					.setParameter("tid", teacher.id())
					.executeUpdate();
			return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM exam_versions").getSingleResult()).longValue();
		});

		// AC1: Teacher assigns exam to class with dueAt in 10 hours (within 24h window)
		Instant dueInTenHours = Instant.now().plus(10, ChronoUnit.HOURS);
		String assignedJson = mvc.perform(post("/api/teacher/exams/versions/" + versionId + "/assignments")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "classroomIds": [%d],
								  "mode": "EXAM",
								  "durationMinutes": 30,
								  "monitorTab": false,
								  "recordingRequired": false,
								  "dueAt": "%s",
								  "rubric": "GENERAL"
								}
								""".formatted(classroomId, dueInTenHours.toString())))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long assignmentId = ((Number) JsonPath.read(assignedJson, "$[0].id")).longValue();

		// Student 1 submits their exam attempt immediately (before deadline scan!)
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/start")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk());
		String submitJson = mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"answers\":{\"q1\":\"A\"},\"timedOut\":false,\"remainingSeconds\":1500}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		long attemptId = ((Number) JsonPath.read(submitJson, "$.attemptId")).longValue();

		// AC3: Run deadline reminder job TWICE -> only Student 2 (unsubmitted) receives 1 reminder; Student 1 gets 0!
		int firstScan = deadlineReminderService.scanAndSendUpcomingDeadlineReminders();
		int secondScan = deadlineReminderService.scanAndSendUpcomingDeadlineReminders();
		assertEquals(1, firstScan);
		assertEquals(0, secondScan);

		// Student 2 sees AC6 (CLASS_JOINED), AC1 ("You have a new assignment from Đinh Thị Mừng"), AND AC3 (DEADLINE_REMINDER)
		mvc.perform(get("/api/notifications?filter=all&limit=20")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student2Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(3))
				.andExpect(jsonPath("$.items[?(@.type == 'CLASS_JOINED')].message")
						.value("Bạn đã tham gia lớp Tiếng Anh 10"))
				.andExpect(jsonPath("$.items[?(@.type == 'CLASS_JOINED')].targetUrl")
						.value("/classes/" + classroomId))
				.andExpect(jsonPath("$.items[?(@.type == 'ASSIGNMENT_CREATED')].message")
						.value("Bạn có bài tập mới từ Đinh Thị Mừng"))
				.andExpect(jsonPath("$.items[?(@.type == 'DEADLINE_REMINDER')]").isNotEmpty());

		// AC4 & AC6: Teacher sees AI_GRADING_READY ("1 submissions are ready for review") and 2 STUDENT_JOINED_CLASS notices
		String expectedTeacherReviewUrl = "/classes/" + classroomId + "/assignments/" + assignmentId
				+ "/submissions?status=pending_review";
		mvc.perform(get("/api/notifications?filter=unread&limit=20")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(3))
				.andExpect(jsonPath("$.items[?(@.type == 'AI_GRADING_READY')].message")
						.value("1 bài nộp đã sẵn sàng để duyệt"))
				.andExpect(jsonPath("$.items[?(@.type == 'AI_GRADING_READY')].targetUrl")
						.value(expectedTeacherReviewUrl))
				.andExpect(jsonPath("$.items[?(@.type == 'STUDENT_JOINED_CLASS')]").isArray())
				.andExpect(jsonPath("$.items[?(@.type == 'STUDENT_JOINED_CLASS')]", org.hamcrest.Matchers.hasSize(2)));

		// AC2: Teacher approves and releases Student 1's result -> Student 1 receives "Results for Unit 4 Final Exam are ready"
		mvc.perform(put("/api/teacher/classes/" + classroomId + "/assignments/" + assignmentId
						+ "/submissions/" + attemptId + "/approval")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"score\":9.5}"))
				.andExpect(status().isOk());
		String reviewPath = "/api/teacher/classes/" + classroomId + "/assignments/" + assignmentId
				+ "/submissions/" + attemptId;
		String workspaceJson = mvc.perform(get(reviewPath + "/workspace")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String verifiedWorkspace = verifiedWorkspaceBody(workspaceJson, new BigDecimal("9.5"));
		var savedWorkspace = mvc.perform(put(reviewPath + "/workspace")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON).content(verifiedWorkspace))
				.andReturn();
		assertEquals(200, savedWorkspace.getResponse().getStatus(), savedWorkspace.getResponse().getContentAsString());
		mvc.perform(post(reviewPath + "/release")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
				.andExpect(status().isOk());

		String student1FeedJson = mvc.perform(get("/api/notifications?filter=unread&limit=20")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(3))
				.andExpect(jsonPath("$.items[?(@.type == 'CLASS_JOINED')].message")
						.value("Bạn đã tham gia lớp Tiếng Anh 10"))
				.andExpect(jsonPath("$.items[?(@.type == 'RESULTS_READY')].message")
						.value("Kết quả bài Unit 4 Final Exam đã sẵn sàng"))
				.andExpect(jsonPath("$.items[?(@.type == 'RESULTS_READY')].targetUrl")
						.value("/assignments/" + assignmentId + "/results"))
				.andReturn().getResponse().getContentAsString();

		// AC5: Mark 1 notification read, verify unread filter, then mark all read
		long firstNotificationId = ((Number) JsonPath.read(student1FeedJson, "$.items[0].id")).longValue();
		mvc.perform(patch("/api/notifications/" + firstNotificationId + "/read")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(2));

		mvc.perform(patch("/api/notifications/read-all")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(0));

		mvc.perform(get("/api/notifications?filter=unread&limit=20")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + student1Token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(0))
				.andExpect(jsonPath("$.items").isEmpty());
	}

	private String login(String email) throws Exception {
		String response = mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(response, "$.accessToken");
	}

	private static String verifiedWorkspaceBody(String workspaceJson, BigDecimal desiredTotal) {
		List<Map<String, Object>> components = JsonPath.read(workspaceJson, "$.components");
		List<Map<String, Object>> suggestions = JsonPath.read(workspaceJson, "$.suggestions");
		BigDecimal fixedTotal = BigDecimal.ZERO;
		BigDecimal editableMaxTotal = BigDecimal.ZERO;
		for (var component : components) {
			BigDecimal maximum = new BigDecimal(component.get("maxScore").toString());
			if (Boolean.TRUE.equals(component.get("editable"))) editableMaxTotal = editableMaxTotal.add(maximum);
			else fixedTotal = fixedTotal.add(scoreValue(component, maximum));
		}
		BigDecimal targetTotal = desiredTotal.min(fixedTotal.add(editableMaxTotal)).max(fixedTotal);
		BigDecimal editableTotal = targetTotal.subtract(fixedTotal);
		var ids = new ArrayList<String>();
		var scores = new StringBuilder("{");
		BigDecimal allocated = BigDecimal.ZERO;
		int editableIndex = 0;
		int editableCount = (int) components.stream().filter(c -> Boolean.TRUE.equals(c.get("editable"))).count();
		for (int i = 0; i < components.size(); i++) {
			var component = components.get(i);
			String id = component.get("id").toString();
			BigDecimal maximum = new BigDecimal(component.get("maxScore").toString());
			boolean editable = Boolean.TRUE.equals(component.get("editable"));
			BigDecimal score;
			if (!editable) score = scoreValue(component, maximum);
			else {
				score = editableIndex == editableCount - 1 ? editableTotal.subtract(allocated)
						: maximum.multiply(editableTotal).divide(editableMaxTotal, 3, RoundingMode.HALF_UP);
				allocated = allocated.add(score);
				editableIndex++;
			}
			if (i > 0) scores.append(',');
			scores.append('"').append(id).append("\":").append(score.toPlainString());
			ids.add('"' + id + '"');
		}
		scores.append('}');
		var resolutions = new StringBuilder("[");
		for (int i = 0; i < suggestions.size(); i++) {
			if (i > 0) resolutions.append(',');
			resolutions.append("{\"id\":\"").append(suggestions.get(i).get("id"))
					.append("\",\"resolution\":\"accepted\"}");
		}
		resolutions.append(']');
		return "{\"version\":" + JsonPath.read(workspaceJson, "$.version") + ",\"scores\":" + scores
				+ ",\"comments\":[],\"suggestions\":" + resolutions + ",\"markReviewed\":true"
				+ ",\"confirmedComponentIds\":[" + String.join(",", ids) + "]"
				+ ",\"feedbackConfirmed\":" + suggestions.isEmpty() + "}";
	}

	private static BigDecimal scoreValue(Map<String, Object> component, BigDecimal fallback) {
		Object score = component.get("score") != null ? component.get("score") : component.get("aiScore");
		return score == null ? fallback : new BigDecimal(score.toString());
	}
}
