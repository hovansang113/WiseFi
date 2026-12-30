package com.wisefi.api.writing;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.attempt.service.AttemptFinalizationService;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.grading.dto.AutomaticResult.FeedbackNote;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient.FeedbackAnalysis;
import com.wisefi.api.grading.service.GradingWorker;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-exam-submit-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:writing-draft-test-schema.sql",
		"wisefi.web.allowed-origin=https://wisefi.example.test",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"wisefi.attempt-expiration-poll-ms=3600000",
		"wisefi.grading.poll-ms=3600000"
})
@AutoConfigureMockMvc
class ExamSubmissionIntegrationTests {
	private static final String PASSWORD = "sample test passphrase";
	private static final String WEB_ORIGIN = "https://wisefi.example.test";

	@Autowired
	private RegistrationService registration;

	@Autowired
	private AttemptRepository attempts;

	@Autowired
	private AttemptFinalizationService finalizationService;

	@Autowired
	private GradingWorker gradingWorker;

	@MockitoBean
	private GroqFeedbackClient feedback;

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
	void listeningCorsAllowsTheConfiguredFrontendOnly() throws Exception {
		String playbackPath = "/api/student/assignments/1/listening/play";
		mvc.perform(options(playbackPath).header(HttpHeaders.ORIGIN, WEB_ORIGIN)
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, WEB_ORIGIN))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "X-Listening-Plays-Remaining"));
		mvc.perform(options(playbackPath).header(HttpHeaders.ORIGIN, "https://another.example.test")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(status().isForbidden());
		mvc.perform(post(playbackPath).header(HttpHeaders.ORIGIN, WEB_ORIGIN))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void listeningConsumesOnePlayEvenWithConcurrentRequestsAndDoesNotExposeTheScript() throws Exception {
		var setup = seedExamAssignment("listening", 1800);
		String assignmentPath = "/api/student/assignments/" + setup.assignmentId();
		String authorization = "Bearer " + setup.studentToken();
		transactions.executeWithoutResult(tx -> {
			var versionId = entityManager.createNativeQuery("SELECT exam_version_id FROM assignments WHERE id = :id")
					.setParameter("id", setup.assignmentId()).getSingleResult();
			entityManager.createNativeQuery("""
					UPDATE exam_versions SET exam_layout = :layout, listening_file_name = 'listening.wav',
						listening_content_type = 'audio/wav', listening_audio = :audio, listening_max_plays = 1
					WHERE id = :id
					""")
					.setParameter("id", versionId)
					.setParameter("layout", """
							{"sections":[{"code":"A1","part":"Listening","title":"Listen",
							"firstQuestion":1,"lastQuestion":1,"listeningScript":"Private teacher transcript"}]}
							""").setParameter("audio", new byte[] {1, 2, 3}).executeUpdate();
		});

		mvc.perform(get(assignmentPath + "/draft").header(HttpHeaders.AUTHORIZATION, authorization))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignment.sections[0].listening").value(true))
				.andExpect(jsonPath("$.assignment.sections[0].listeningScript").doesNotExist());
		mvc.perform(post(assignmentPath + "/listening/play").header(HttpHeaders.AUTHORIZATION, authorization))
				.andExpect(status().isConflict());
		try (var executor = Executors.newFixedThreadPool(2)) {
			Callable<MvcResult> start = () -> mvc.perform(post(assignmentPath + "/attempt/start")
					.header(HttpHeaders.AUTHORIZATION, authorization))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.attemptStatus").value("in_progress"))
					.andReturn();
			for (var result : executor.invokeAll(List.of(start, start))) {
				result.get();
			}

			Callable<MvcResult> play = () -> mvc.perform(post(assignmentPath + "/listening/play")
					.header(HttpHeaders.AUTHORIZATION, authorization)).andReturn();
			var responses = new ArrayList<Integer>();
			for (var result : executor.invokeAll(List.of(play, play))) {
				var response = result.get().getResponse();
				responses.add(response.getStatus());
				if (response.getStatus() == 200) {
					assertEquals("0", response.getHeader("X-Listening-Plays-Remaining"));
					assertEquals("no-store", response.getHeader(HttpHeaders.CACHE_CONTROL));
					assertEquals(3, response.getContentAsByteArray().length);
				}
			}
			assertEquals(List.of(200, 409), responses.stream().sorted().toList());
		}
		mvc.perform(get(assignmentPath + "/listening").header(HttpHeaders.AUTHORIZATION, authorization))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$.remainingPlays").value(0));
	}

	@Test
	void validatesMultipleChoiceAndEssayWordLimitsAndPreventsDuplicateSubmissions() throws Exception {
		var setup = seedExamAssignment("submit1", 1800);
		String studentToken = setup.studentToken();
		long assignmentId = setup.assignmentId();

		// Start attempt
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/start")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("in_progress"))
				.andExpect(jsonPath("$.deadlineAt").isNotEmpty());

		// 1. Unanswered MC & Essay -> blocked (400 VALIDATION_FAILED)
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"answers\":{},\"timedOut\":false,\"remainingSeconds\":1700}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

		// 2. MC answered, Essay too short (3 words < minWords 5) -> blocked
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"answers\":{\"q1\":\"A\",\"q2\":\"Too short here\"},\"timedOut\":false,\"remainingSeconds\":1690}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

		// 3. Valid MC + Essay (6 words within 5..12) -> concurrent submissions create only 1 official submission
		String validPayload = "{\"answers\":{\"q1\":\"B\",\"q2\":\"I like reading books on weekends.\"},\"timedOut\":false,\"remainingSeconds\":1600}";
		var executor = Executors.newFixedThreadPool(2);
		try {
			Callable<MvcResult> submitCall = () -> mvc.perform(
							post("/api/student/assignments/" + assignmentId + "/attempt/submit")
									.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
									.contentType(MediaType.APPLICATION_JSON)
									.content(validPayload))
					.andReturn();

			List<Future<MvcResult>> futures = executor.invokeAll(List.of(submitCall, submitCall));
			List<Integer> statuses = new ArrayList<>();
			for (Future<MvcResult> f : futures) {
				statuses.add(f.get().getResponse().getStatus());
			}
			assertTrue(statuses.contains(200), "One concurrent submit should succeed: " + statuses);
			assertTrue(statuses.contains(409), "Duplicate concurrent submit should be rejected: " + statuses);
		} finally {
			executor.shutdown();
		}

		// Verify exactly 1 finalized attempt and read-only re-access
		AttemptEntity saved = attempts.findByAssignmentIdAndStudentId(assignmentId, setup.studentId()).orElseThrow();
		assertEquals("submitted", saved.getStatus());
		assertNotNull(saved.getSubmittedAt());

		mvc.perform(get("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("submitted"))
				.andExpect(jsonPath("$.submittedAt").isNotEmpty())
				.andExpect(jsonPath("$.answers.q1").value("B"))
				.andExpect(jsonPath("$.answers.q2").value("I like reading books on weekends."))
				.andExpect(jsonPath("$.assignment.editable").value(false));

		// Further edits rejected
		mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"edited\",\"expectedVersion\":0}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.errorCode").value("SUBMISSION_FINALIZED"));
	}

	@Test
	void examResultsRemainPrivateUntilTheOwningTeacherApprovesAndPublishes() throws Exception {
		var setup = seedExamAssignment("feedback", 1800);
		var other = seedExamAssignment("otherfeedback", 1800);
		transactions.executeWithoutResult(tx -> entityManager.createNativeQuery("""
				UPDATE exam_versions SET exam_layout = :layout
				WHERE id = (SELECT exam_version_id FROM assignments WHERE id = :assignmentId)
				""").setParameter("layout", """
				{"format":"EXAM","writingCriteria":["Use correct verb tenses.","Include an example."]}
				""").setParameter("assignmentId", setup.assignmentId()).executeUpdate());
		String student = "Bearer " + setup.studentToken();
		String teacher = "Bearer " + setup.teacherToken();
		String assignment = "/api/student/assignments/" + setup.assignmentId();
		String teacherAssignment = "/api/teacher/classes/" + setup.classroomId() + "/assignments/" + setup.assignmentId();
		String teacherResults = teacherAssignment + "/results";
		when(feedback.isEnabled()).thenReturn(true);
		when(feedback.analyzeForReview(anyList(), anyList(), any())).thenReturn(new FeedbackAnalysis(
				List.of(new FeedbackNote("Grammar", "Cần luyện ngữ pháp.", "Làm thêm bài chia động từ.")),
				Map.of("item_1", new BigDecimal("9"))));

		mvc.perform(post(assignment + "/attempt/start").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.correctAnswers").doesNotExist());
		mvc.perform(get(assignment + "/submission").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.correctAnswers").doesNotExist());
		mvc.perform(post(assignment + "/attempt/submit").header(HttpHeaders.AUTHORIZATION, student)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"answers":{"q1":"B","q2":"HS feedback student.feedback@wisefi.vn enjoy reading."}, "timedOut":false}
								"""))
				.andExpect(status().isOk());
		long attemptId = attempts.findByAssignmentIdAndStudentId(setup.assignmentId(), setup.studentId())
				.orElseThrow().getId();
		String review = teacherAssignment + "/submissions/" + attemptId;
		mvc.perform(get(assignment + "/submission").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.submissionState").value("submitted"))
				.andExpect(jsonPath("$.teacherApproved").value(false))
				.andExpect(jsonPath("$.automaticResult").doesNotExist())
				.andExpect(jsonPath("$.correctAnswers").doesNotExist());
		mvc.perform(get("/api/student/dashboard").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recentAssignments[0].status").value("submitted"))
				.andExpect(jsonPath("$.recentAssignments[0].score").doesNotExist());
		mvc.perform(post(review + "/release").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isConflict());

		gradingWorker.processPending();
		verify(feedback).analyzeForReview(anyList(), argThat(samples -> samples.size() == 2
				&& samples.stream().anyMatch(sample -> "[ẩn] [ẩn] enjoy reading.".equals(sample.answer()))
				&& samples.stream().anyMatch(sample -> "Opt B".equals(sample.answer())
						&& "Opt A".equals(sample.expectedAnswer()))),
				eq(List.of("Use correct verb tenses.", "Include an example.")));

		mvc.perform(get(review).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewStatus").value("pending_review"))
				.andExpect(jsonPath("$.writingCriteria[0]").value("Use correct verb tenses."))
				.andExpect(jsonPath("$.aiDraftScore").value(6.0))
				.andExpect(jsonPath("$.answers[0].expectedAnswer").value("Opt A"))
				.andExpect(jsonPath("$.answers[1].expectedAnswer").value(""));
		mvc.perform(put(review + "/approval").header(HttpHeaders.AUTHORIZATION, "Bearer " + other.teacherToken())
				.contentType(MediaType.APPLICATION_JSON).content("{\"score\":9}"))
				.andExpect(status().isNotFound());
		mvc.perform(put(review + "/approval").header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content("{\"score\":11}"))
				.andExpect(status().isBadRequest());
		mvc.perform(put(review + "/approval").header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content("{\"score\":7.5}"))
				.andExpect(status().isOk());
		mvc.perform(get(assignment + "/submission").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.publishedScore").doesNotExist())
				.andExpect(jsonPath("$.automaticResult").doesNotExist())
				.andExpect(jsonPath("$.correctAnswers").doesNotExist());
		String workspaceJson = mvc.perform(get(review + "/workspace").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String verifiedBody = verifiedWorkspaceBody(workspaceJson, new BigDecimal("7.5"), "[]", true);
		var savedVerifiedWorkspace = mvc.perform(put(review + "/workspace").header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content(verifiedBody)).andReturn();
		assertEquals(200, savedVerifiedWorkspace.getResponse().getStatus(), savedVerifiedWorkspace.getResponse().getContentAsString());
		BigDecimal workspaceTotal = new BigDecimal(JsonPath.read(savedVerifiedWorkspace.getResponse().getContentAsString(), "$.totalScore").toString());
		BigDecimal publishedScore = workspaceTotal.setScale(1, RoundingMode.HALF_UP);
		mvc.perform(post(teacherAssignment + "/submissions/release").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.releasedCount").value(1))
				.andExpect(jsonPath("$.skippedCount").value(0));
		mvc.perform(post(review + "/release").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk());
		mvc.perform(get(assignment + "/submission").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.submissionState").value("results_available"))
				.andExpect(jsonPath("$.teacherApproved").value(true))
				.andExpect(jsonPath("$.publishedScore").value(publishedScore.doubleValue()))
				.andExpect(jsonPath("$.automaticResult.score").doesNotExist())
				.andExpect(jsonPath("$.correctAnswers.q1").value("A"))
				.andExpect(jsonPath("$.correctAnswers.q2").doesNotExist())
				.andExpect(jsonPath("$.automaticResult.analysisStatus").value("ready"))
				.andExpect(jsonPath("$.automaticResult.feedback[0].topic").value("Grammar"));
		mvc.perform(get("/api/student/dashboard").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recentAssignments[0].status").value("results_available"))
				.andExpect(jsonPath("$.recentAssignments[0].score").value(publishedScore.doubleValue()));
		mvc.perform(get(teacherResults).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$[0].studentName").value("HS feedback"))
				.andExpect(jsonPath("$[0].publishedScore").value(workspaceTotal.doubleValue()))
				.andExpect(jsonPath("$[0].automaticResult.details.topics[0].incorrect").value(1))
				.andExpect(jsonPath("$[0].automaticResult.feedback[0].recommendation").value("Làm thêm bài chia động từ."));
		mvc.perform(get(teacherResults).header(HttpHeaders.AUTHORIZATION, "Bearer " + other.teacherToken()))
				.andExpect(status().isNotFound());
		mvc.perform(get(teacherResults).header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isForbidden());
		mvc.perform(get(assignment + "/submission").header(HttpHeaders.AUTHORIZATION, "Bearer " + other.studentToken()))
				.andExpect(status().isNotFound());
	}

	@Test
	void practiceShowsScoreAndAnswerKeyImmediatelyWithoutTeacherReview() throws Exception {
		var setup = seedAssignment("practice", "practice", null);
		String student = "Bearer " + setup.studentToken();
		String assignment = "/api/student/assignments/" + setup.assignmentId();
		mvc.perform(post(assignment + "/attempt/submit").header(HttpHeaders.AUTHORIZATION, student)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"answers":{"q1":"A","q2":"I enjoy reading books every weekend."},"timedOut":false}
						"""))
				.andExpect(status().isOk());
		mvc.perform(get(assignment + "/submission").header(HttpHeaders.AUTHORIZATION, student))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.submissionState").value("results_available"))
				.andExpect(jsonPath("$.teacherApproved").value(false))
				.andExpect(jsonPath("$.automaticResult.score").value(10))
				.andExpect(jsonPath("$.correctAnswers.q1").value("A"));
	}

	@Test
	void expiredExamAutoFinalizesLatestDraftWithDeadlineAsCutoffTimestamp() throws Exception {
		var setup = seedExamAssignment("timeout1", 1800);
		String studentToken = setup.studentToken();
		long assignmentId = setup.assignmentId();

		// Save partial draft (only q1 answered, q2 unanswered)
		mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"\",\"expectedVersion\":0,\"answers\":{\"q1\":\"A\"},\"remainingSeconds\":10}"))
				.andExpect(status().isOk());

		// Simulate deadline having passed in the database
		Instant pastDeadline = Instant.parse("2026-12-20T10:00:00Z");
		transactions.executeWithoutResult(tx -> entityManager.createNativeQuery(
						"UPDATE attempts SET started_at = :started, deadline_at = :deadline WHERE assignment_id = :aid AND student_id = :sid")
				.setParameter("started", pastDeadline.minusSeconds(1800))
				.setParameter("deadline", pastDeadline)
				.setParameter("aid", assignmentId)
				.setParameter("sid", setup.studentId())
				.executeUpdate());

		// Scheduler fallback automatically finalizes even without user confirmation
		finalizationService.finalizeAllExpiredAttempts();

		AttemptEntity finalized = attempts.findByAssignmentIdAndStudentId(assignmentId, setup.studentId()).orElseThrow();
		assertEquals("timed_out", finalized.getStatus());
		assertEquals(pastDeadline, finalized.getSubmittedAt());
		assertEquals(0, finalized.getRemainingSeconds());

		mvc.perform(get("/api/student/assignments/" + assignmentId + "/submission")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.autoSubmitted").value(true))
				.andExpect(jsonPath("$.automaticResult").doesNotExist())
				.andExpect(jsonPath("$.correctAnswers").doesNotExist());

		// Confirming after auto-finalization succeeds idempotently and preserves cutoff timestamp
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"answers\":{\"q1\":\"A\"},\"timedOut\":true,\"remainingSeconds\":0}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("timed_out"))
				.andExpect(jsonPath("$.submittedAt").value(pastDeadline.toString()))
				.andExpect(jsonPath("$.assignment.editable").value(false));
	}

	@Test
	void savingAnswersUpdatesSavedAtTimestampAndReopenCalculatesRemainingFromDeadline() throws Exception {
		var setup = seedExamAssignment("autosave1", 3000);
		String studentToken = setup.studentToken();
		long assignmentId = setup.assignmentId();

		// 1. First save (MC answer with empty content)
		String firstSave = mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"\",\"expectedVersion\":0,\"answers\":{\"q1\":\"A\"},\"remainingSeconds\":2990}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.savedAt").isNotEmpty())
				.andReturn().getResponse().getContentAsString();
		String firstSavedAt = JsonPath.read(firstSave, "$.savedAt");
		Number version1 = JsonPath.read(firstSave, "$.version");

		Thread.sleep(25);

		// 2. Second save (only answers changed, content still empty) -> savedAt must advance!
		String secondSave = mvc.perform(put("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"\",\"expectedVersion\":" + version1.longValue()
								+ ",\"answers\":{\"q1\":\"B\"},\"remainingSeconds\":2980}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.savedAt").isNotEmpty())
				.andReturn().getResponse().getContentAsString();
		String secondSavedAt = JsonPath.read(secondSave, "$.savedAt");
		assertTrue(Instant.parse(secondSavedAt).isAfter(Instant.parse(firstSavedAt)),
				"savedAt should advance when answers are updated even if content is empty");

		// 3. Simulate 1200 seconds elapsed since start by shifting started_at and deadline_at back
		Instant now = Instant.now();
		transactions.executeWithoutResult(tx -> entityManager.createNativeQuery(
						"UPDATE attempts SET started_at = :started, deadline_at = :deadline WHERE assignment_id = :aid AND student_id = :sid")
				.setParameter("started", now.minusSeconds(1200))
				.setParameter("deadline", now.plusSeconds(1800))
				.setParameter("aid", assignmentId)
				.setParameter("sid", setup.studentId())
				.executeUpdate());

		// 4. Reopening draft returns latest savedAt and remainingSeconds calculated from deadline (~1800s, not 3000s)
		String reopened = mvc.perform(get("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.savedAt").isNotEmpty())
				.andExpect(jsonPath("$.answers.q1").value("B"))
				.andReturn().getResponse().getContentAsString();
		String reopenedSavedAt = JsonPath.read(reopened, "$.savedAt");
		assertEquals(
				Instant.parse(secondSavedAt).truncatedTo(java.time.temporal.ChronoUnit.MILLIS),
				Instant.parse(reopenedSavedAt).truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
		int remaining = ((Number) JsonPath.read(reopened, "$.remainingSeconds")).intValue();
		assertTrue(remaining >= 1790 && remaining <= 1805,
				"Remaining seconds should be derived from deadlineAt (~1800s), got: " + remaining);
	}

	@Test
	void writeAbout50WordsEssayAllowsUpTo50WordsWithoutMinimumAndBlocksOver50() throws Exception {
		var teacher = registration.register(new RegisterRequest("GV Max50", "teacher.max50@wisefi.vn", PASSWORD));
		var student = registration.register(new RegisterRequest("HS Max50", "student.max50@wisefi.vn", PASSWORD));
		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String teacherToken = login(teacher.email());
		String studentToken = login(student.email());

		String classJson = mvc.perform(post("/api/classes")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"ENG-10A · Max50\",\"subjectLevel\":\"English 10\",\"academicYear\":\"2026-2027\",\"term\":\"HK1\",\"submissionRule\":\"flexible\",\"defaultRubric\":\"general\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Number classroomId = JsonPath.read(classJson, "$.id");
		String joinCode = JsonPath.read(classJson, "$.joinCode");

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + joinCode + "\"}"))
				.andExpect(status().isCreated());

		Long assignmentId = transactions.execute(tx -> {
			entityManager.createNativeQuery("INSERT INTO exams (owner_teacher_id) VALUES (:teacherId)")
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			Number examId = (Number) entityManager.createNativeQuery("SELECT MAX(id) FROM exams").getSingleResult();
			entityManager.createNativeQuery(
							"INSERT INTO exam_versions (exam_id, version_no, title, instructions, questions, approved_by, approved_at) " +
									"VALUES (:examId, 1, 'Tourism Essay', 'Answer the essay.', " +
									"'[{\"id\":\"q41\",\"type\":\"ESSAY\",\"prompt\":\"Write about 50 words.\",\"topic\":\"essay\",\"points\":1.5,\"options\":{}}]', " +
									":teacherId, CURRENT_TIMESTAMP)")
					.setParameter("examId", examId.longValue())
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			Number versionId = (Number) entityManager.createNativeQuery("SELECT MAX(id) FROM exam_versions").getSingleResult();
			entityManager.createNativeQuery(
							"INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, duration_seconds) " +
									"VALUES (:classId, :versionId, :teacherId, 'exam', 3000)")
					.setParameter("classId", classroomId.longValue())
					.setParameter("versionId", versionId.longValue())
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM assignments").getSingleResult()).longValue();
		});

		// Draft context exposes minWords = null, maxWords = 50
		mvc.perform(get("/api/student/assignments/" + assignmentId + "/draft")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignment.questions[0].minWords").isEmpty())
				.andExpect(jsonPath("$.assignment.questions[0].maxWords").value(50));

		// 51 words -> blocked
		String fiftyOneWords = "word ".repeat(51).trim();
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"answers\":{\"q41\":\"" + fiftyOneWords + "\"},\"timedOut\":false,\"remainingSeconds\":2900}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

		// 39 words -> allowed and submitted
		String thirtyNineWords = "word ".repeat(39).trim();
		mvc.perform(post("/api/student/assignments/" + assignmentId + "/attempt/submit")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"answers\":{\"q41\":\"" + thirtyNineWords + "\"},\"timedOut\":false,\"remainingSeconds\":2890}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.attemptStatus").value("submitted"));
	}

	private SeededSetup seedExamAssignment(String tag, int durationSeconds) throws Exception {
		return seedAssignment(tag, "exam", durationSeconds);
	}

	@Test
	void workspacePersistsSentenceCommentAuditsAndEnforcesReviewBeforeRelease() throws Exception {
		var setup=seedExamAssignment("workspace",1800);
		when(feedback.isEnabled()).thenReturn(false);
		String student="Bearer "+setup.studentToken(),teacher="Bearer "+setup.teacherToken();
		String assignment="/api/student/assignments/"+setup.assignmentId();
		mvc.perform(post(assignment+"/attempt/start").header(HttpHeaders.AUTHORIZATION,student)).andExpect(status().isOk());
		mvc.perform(post(assignment+"/attempt/submit").header(HttpHeaders.AUTHORIZATION,student).contentType(MediaType.APPLICATION_JSON)
				.content("""
				{"answers":{"q1":"A","q2":"I enjoy reading books every day."},"timedOut":false}
				""")).andExpect(status().isOk());
		long attempt=attempts.findByAssignmentIdAndStudentId(setup.assignmentId(),setup.studentId()).orElseThrow().getId();
		String review="/api/teacher/classes/"+setup.classroomId()+"/assignments/"+setup.assignmentId()+"/submissions/"+attempt;
		String initialWorkspace=mvc.perform(get(review+"/workspace").header(HttpHeaders.AUTHORIZATION,teacher)).andExpect(status().isOk())
				.andExpect(jsonPath("$.answers[1].sentences[0].id").value("q2:1"))
				.andExpect(jsonPath("$.components[1].aiScore").doesNotExist()).andReturn().getResponse().getContentAsString();
		String body=verifiedWorkspaceBody(initialWorkspace,new BigDecimal("8.333"),"[{\"id\":\"comment1\",\"sentenceId\":\"q2:1\",\"text\":\"Good example.\"}]",true);
		var savedWorkspace=mvc.perform(put(review+"/workspace").header(HttpHeaders.AUTHORIZATION,teacher).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
		assertEquals(200,savedWorkspace.getResponse().getStatus(),savedWorkspace.getResponse().getContentAsString());
		assertEquals("approved",JsonPath.read(savedWorkspace.getResponse().getContentAsString(),"$.reviewStatus"));
		assertEquals(8.333,((Number)JsonPath.read(savedWorkspace.getResponse().getContentAsString(),"$.totalScore")).doubleValue(),0.001);
		mvc.perform(get(assignment+"/review-comments").header(HttpHeaders.AUTHORIZATION,student)).andExpect(status().isNotFound());
		mvc.perform(put(review+"/workspace").header(HttpHeaders.AUTHORIZATION,teacher).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
		mvc.perform(put(review+"/approval").header(HttpHeaders.AUTHORIZATION,teacher).contentType(MediaType.APPLICATION_JSON).content("{\"score\":10}")).andExpect(status().isConflict());
		mvc.perform(post(review+"/release").header(HttpHeaders.AUTHORIZATION,teacher)).andExpect(status().isOk());
		mvc.perform(get(assignment+"/review-comments").header(HttpHeaders.AUTHORIZATION,student)).andExpect(status().isOk())
				.andExpect(jsonPath("$.comments[0].text").value("Good example."));
		Number audits=transactions.execute(tx->(Number)entityManager.createNativeQuery("select count(*) from submission_review_audit where attempt_id=:id").setParameter("id",attempt).getSingleResult());
		assertEquals(5,audits.intValue());
	}

	private static String verifiedWorkspaceBody(String workspaceJson, BigDecimal desiredTotal, String commentsJson,
			boolean markReviewed) {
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
		List<String> confirmedIds = new ArrayList<>();
		StringBuilder scores = new StringBuilder("{");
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
			confirmedIds.add('"' + id + '"');
		}
		scores.append('}');
		StringBuilder resolvedSuggestions = new StringBuilder("[");
		for (int i = 0; i < suggestions.size(); i++) {
			if (i > 0) resolvedSuggestions.append(',');
			resolvedSuggestions.append("{\"id\":\"").append(suggestions.get(i).get("id"))
					.append("\",\"resolution\":\"accepted\"}");
		}
		resolvedSuggestions.append(']');
		return "{\"version\":" + JsonPath.read(workspaceJson, "$.version")
				+ ",\"scores\":" + scores + ",\"comments\":" + commentsJson
				+ ",\"suggestions\":" + resolvedSuggestions + ",\"markReviewed\":" + markReviewed
				+ ",\"confirmedComponentIds\":[" + String.join(",", confirmedIds) + "]"
				+ ",\"feedbackConfirmed\":" + suggestions.isEmpty() + "}";
	}

	private static BigDecimal scoreValue(Map<String, Object> component, BigDecimal fallback) {
		Object score = component.get("score") != null ? component.get("score") : component.get("aiScore");
		return score == null ? fallback : new BigDecimal(score.toString());
	}

	private SeededSetup seedAssignment(String tag, String mode, Integer durationSeconds) throws Exception {
		var teacher = registration.register(new RegisterRequest("GV " + tag, "teacher." + tag + "@wisefi.vn", PASSWORD));
		var student = registration.register(new RegisterRequest("HS " + tag, "student." + tag + "@wisefi.vn", PASSWORD));

		transactions.executeWithoutResult(tx -> entityManager
				.createQuery("update UserEntity u set u.role = 'teacher' where u.id = :id")
				.setParameter("id", teacher.id())
				.executeUpdate());

		String teacherToken = login(teacher.email());
		String studentToken = login(student.email());

		String classJson = mvc.perform(post("/api/classes")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"ENG-10A · Exam Class\",\"subjectLevel\":\"English 10\",\"academicYear\":\"2026-2027\",\"term\":\"HK1\",\"submissionRule\":\"flexible\",\"defaultRubric\":\"general\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Number classroomId = JsonPath.read(classJson, "$.id");
		String joinCode = JsonPath.read(classJson, "$.joinCode");

		mvc.perform(post("/api/student/classes/join")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + joinCode + "\"}"))
				.andExpect(status().isCreated());

		Long assignmentId = transactions.execute(tx -> {
			entityManager.createNativeQuery("INSERT INTO exams (owner_teacher_id) VALUES (:teacherId)")
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			Number examId = (Number) entityManager.createNativeQuery("SELECT MAX(id) FROM exams").getSingleResult();
			entityManager.createNativeQuery(
							"INSERT INTO exam_versions (exam_id, version_no, title, instructions, questions, answer_key, approved_by, approved_at) " +
									"VALUES (:examId, 1, 'Midterm Exam', 'Complete all questions.', " +
									"'[{\"id\":\"q1\",\"type\":\"MULTIPLE_CHOICE\",\"prompt\":\"Choose best\",\"topic\":\"Grammar\",\"points\":1,\"options\":{\"A\":\"Opt A\",\"B\":\"Opt B\"}}," +
									"{\"id\":\"q2\",\"type\":\"ESSAY\",\"prompt\":\"Write 5-12 words about hobbies\",\"topic\":\"Writing\",\"points\":2,\"options\":{},\"minWords\":5,\"maxWords\":12}]', " +
									"'{\"q1\":\"A\",\"q2\":\"I usually read books.\"}', :teacherId, CURRENT_TIMESTAMP)")
					.setParameter("examId", examId.longValue())
					.setParameter("teacherId", teacher.id())
					.executeUpdate();
			Number versionId = (Number) entityManager.createNativeQuery("SELECT MAX(id) FROM exam_versions").getSingleResult();
			entityManager.createNativeQuery(
							"INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, duration_seconds) " +
									"VALUES (:classId, :versionId, :teacherId, :mode, :duration)")
					.setParameter("classId", classroomId.longValue())
					.setParameter("versionId", versionId.longValue())
					.setParameter("teacherId", teacher.id())
					.setParameter("mode", mode)
					.setParameter("duration", durationSeconds)
					.executeUpdate();
			return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM assignments").getSingleResult()).longValue();
		});

		return new SeededSetup(student.id(), studentToken, assignmentId, classroomId.longValue(), teacherToken);
	}

	private String login(String email) throws Exception {
		String response = mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(response, "$.accessToken");
	}

	private record SeededSetup(long studentId, String studentToken, long assignmentId, long classroomId,
			String teacherToken) {
	}
}
