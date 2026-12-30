package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.grading.pii.PiiAnonymizerService;
import com.wisefi.api.grading.pii.PiiTokenVault;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.submission.dto.request.StudentAiAssistantRequest;
import com.wisefi.api.submission.dto.request.SubmitAiPracticeRequest;
import com.wisefi.api.submission.entity.StudentAiConversationEntity;
import com.wisefi.api.submission.entity.StudentAiMessageEntity;
import com.wisefi.api.submission.repository.StudentAiConversationRepository;
import com.wisefi.api.submission.repository.StudentAiMessageRepository;
import com.wisefi.api.submission.repository.StudentSubmissionRepository;
import com.wisefi.api.submission.repository.StudentSubmissionRepository.SubmissionRow;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StudentAiAssistantServiceTests {
	private static final String QUESTIONS = """
			[
			  {
			    "id": "q2",
			    "type": "MULTIPLE_CHOICE",
			    "topic": "time management",
			    "prompt": "According to the speaker, what should students create to manage their time?",
			    "options": {"A": "A monthly budget", "B": "A weekly schedule", "C": "A list of friends", "D": "A reading list"}
			  }
			]
			""";
	private static final String ANSWER_KEY = "{\"q2\":\"B\"}";
	private static final String ITEM_RESULTS = """
			{"version":1,"reviewCount":0,"possiblePoints":10,"sections":[],"topics":[],"items":{"q2":{"status":"incorrect","topic":"time management"}}}
			""";
	private static final String TOPIC_ANALYSIS = """
			[{"topic":"time management","observation":"Bạn nhầm lẫn giữa quản lý tiền và quản lý thời gian.","recommendation":"Nghe lại từ khóa schedule."}]
			""";

	private StudentSubmissionRepository submissions;
	private AttemptRepository attempts;
	private WritingDraftRepository drafts;
	private UserRepository users;
	private StudentAiConversationRepository conversations;
	private StudentAiMessageRepository messages;
	private MockRestServiceServer server;
	private StudentAiAssistantService service;
	private ObjectMapper mapper;

	@BeforeEach
	void setUp() {
		submissions = mock(StudentSubmissionRepository.class);
		attempts = mock(AttemptRepository.class);
		drafts = mock(WritingDraftRepository.class);
		users = mock(UserRepository.class);
		conversations = mock(StudentAiConversationRepository.class);
		messages = mock(StudentAiMessageRepository.class);
		mapper = new ObjectMapper();
		var builder = RestClient.builder().baseUrl("https://api.groq.com/openai/v1");
		server = MockRestServiceServer.bindTo(builder).build();
		var groqFeedback = mock(GroqFeedbackClient.class);
		when(groqFeedback.isEnabled()).thenReturn(true);
		var resultView = new AutomaticResultView(mapper, groqFeedback);
		var anonymizer = new PiiAnonymizerService(new PiiTokenVault(mapper, ""));
		service = new StudentAiAssistantService(
				submissions, attempts, drafts, users, resultView, anonymizer,
				conversations, messages, builder.build(), mapper, "openai/gpt-oss-20b", "test-key");
	}

	@Test
	void rejectsUnreleasedExamSubmission() {
		when(submissions.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(row("pending_review")));
		var ex = assertThrows(ResponseStatusException.class, () ->
				service.askAssistant(7L, 502L, new StudentAiAssistantRequest("q2", null)));
		assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
	}

	@Test
	void generatesInitialExplanationWithExactQuestionAndTeacherFeedback() throws Exception {
		when(submissions.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(row("sent")));
		var attempt = mock(AttemptEntity.class);
		when(attempt.getAnswers()).thenReturn("{\"q2\":\"A\"}");
		when(attempts.findById(9001L)).thenReturn(Optional.of(attempt));

		var student = mock(UserEntity.class);
		when(student.getId()).thenReturn(7L);
		when(student.getFullName()).thenReturn("Đinh Thị Mừng");
		when(student.getEmail()).thenReturn("mung@wisefi.vn");
		when(users.findById(7L)).thenReturn(Optional.of(student));

		when(conversations.findByStudentIdAndAttemptIdAndQuestionId(7L, 9001L, "q2"))
				.thenReturn(Optional.empty());
		var savedConv = new StudentAiConversationEntity(
				7L, 502L, 9001L, "q2", "MULTIPLE_CHOICE", "time management", "time management",
				"According to the speaker...", Instant.now());
		setConversationId(savedConv, 42L);
		when(conversations.save(any())).thenReturn(savedConv);
		when(messages.findByConversationIdOrderByCreatedAtAscIdAsc(42L))
				.thenReturn(List.of(new StudentAiMessageEntity(
						42L, "assistant", "Đáp án đúng là B. A weekly schedule.", false, Instant.now())));

		String groqPayload = mapper.writeValueAsString(Map.of(
				"choices", List.of(Map.of(
						"finish_reason", "stop",
						"message", Map.of("content",
								"{\"answer\":\"Đáp án đúng là B. A weekly schedule.\",\"offTopic\":false}")))));

		server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().string(containsString("A. A monthly budget")))
				.andExpect(content().string(containsString("B. A weekly schedule")))
				.andExpect(content().string(containsString("Bạn nhầm lẫn giữa quản lý tiền")))
				.andExpect(content().string(not(containsString("Đinh Thị Mừng"))))
				.andExpect(content().string(not(containsString("mung@wisefi.vn"))))
				.andRespond(withSuccess(groqPayload, MediaType.APPLICATION_JSON));

		var result = service.askAssistant(7L, 502L, new StudentAiAssistantRequest("q2", null));

		assertEquals(42L, result.conversationId());
		assertEquals("q2", result.questionId());
		assertEquals(1, result.messages().size());
		assertFalse(result.messages().get(0).offTopic());
		server.verify();
	}

	@Test
	void returnsExistingConversationWithoutCallingGroqOnDuplicateInitialRequest() {
		when(submissions.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(row("sent")));
		var attempt = mock(AttemptEntity.class);
		when(attempt.getAnswers()).thenReturn("{\"q2\":\"A\"}");
		when(attempts.findById(9001L)).thenReturn(Optional.of(attempt));

		var existing = new StudentAiConversationEntity(
				7L, 502L, 9001L, "q2", "MULTIPLE_CHOICE", "time management", "time management",
				"According to the speaker...", Instant.now());
		setConversationId(existing, 42L);
		when(conversations.findByStudentIdAndAttemptIdAndQuestionId(7L, 9001L, "q2"))
				.thenReturn(Optional.of(existing));
		when(messages.findByConversationIdOrderByCreatedAtAscIdAsc(42L))
				.thenReturn(List.of(new StudentAiMessageEntity(
						42L, "assistant", "Saved explanation.", false, Instant.now())));

		var result = service.askAssistant(7L, 502L, new StudentAiAssistantRequest("q2", null));

		assertEquals("Saved explanation.", result.messages().get(0).content());
		verifyNoInteractions(users);
		server.verify();
	}

	@Test
	void mapsGroq429ToTooManyRequests() {
		when(submissions.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(row("sent")));
		var attempt = mock(AttemptEntity.class);
		when(attempt.getAnswers()).thenReturn("{\"q2\":\"A\"}");
		when(attempts.findById(9001L)).thenReturn(Optional.of(attempt));

		var student = mock(UserEntity.class);
		when(student.getId()).thenReturn(7L);
		when(student.getFullName()).thenReturn("Đinh Thị Mừng");
		when(student.getEmail()).thenReturn("mung@wisefi.vn");
		when(users.findById(7L)).thenReturn(Optional.of(student));
		when(conversations.findByStudentIdAndAttemptIdAndQuestionId(7L, 9001L, "q2"))
				.thenReturn(Optional.empty());

		server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
				.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

		var ex = assertThrows(ResponseStatusException.class, () ->
				service.askAssistant(7L, 502L, new StudentAiAssistantRequest("q2", "Why?")));
		assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
		assertTrue(ex.getReason().contains("busy"));
	}

	@Test
	void mapsNetworkTimeoutToGatewayTimeoutAndRestoresQuestionContext() {
		when(submissions.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(row("sent")));
		var attempt = mock(AttemptEntity.class);
		when(attempt.getAnswers()).thenReturn("{\"q2\":\"A\"}");
		when(attempts.findById(9001L)).thenReturn(Optional.of(attempt));

		var student = mock(UserEntity.class);
		when(student.getId()).thenReturn(7L);
		when(student.getFullName()).thenReturn("Đinh Thị Mừng");
		when(student.getEmail()).thenReturn("mung@wisefi.vn");
		when(users.findById(7L)).thenReturn(Optional.of(student));

		var existing = new StudentAiConversationEntity(
				7L, 502L, 9001L, "q2", "MULTIPLE_CHOICE", "time management", "time management",
				"According to the speaker...", Instant.now());
		setConversationId(existing, 42L);
		when(conversations.findByStudentIdAndAttemptIdAndQuestionId(7L, 9001L, "q2"))
				.thenReturn(Optional.of(existing));
		when(messages.findByConversationIdOrderByCreatedAtAscIdAsc(42L))
				.thenReturn(List.of(new StudentAiMessageEntity(
						42L, "assistant", "Saved explanation.", false, Instant.now())));

		var restored = service.getConversation(7L, 502L, "q2").orElseThrow();
		assertEquals("A. A monthly budget", restored.studentAnswer());
		assertEquals("B. A weekly schedule", restored.correctAnswer());

		server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
				.andRespond(req -> {
					throw new ResourceAccessException("Read timed out");
				});

		var ex = assertThrows(ResponseStatusException.class, () ->
				service.askAssistant(7L, 502L, new StudentAiAssistantRequest("q2", "trả lời bằng tiếng anh giúp mình")));
		assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getStatusCode());
	}

	@Test
	void generatesPersonalizedPracticeFromExamWeakTopics() throws Exception {
		Instant now = Instant.parse("2026-12-29T02:00:00Z");
		String itemResults = """
				{"version":1,"reviewCount":0,"possiblePoints":10,"sections":[],
				"topics":[{"label":"time management","correct":1,"incorrect":2,"blank":0,"review":0}],
				"items":{"q2":{"status":"incorrect","topic":"time management"}}}
				""";
		var practiceRow = new SubmissionRow(
				502L, 101L, "ENG-10A · Tiếng Anh 10", "Lê Thanh Nam", "Exam final", "exam",
				9001L, "submitted", now.minusSeconds(1800), now, now, "ready",
				new BigDecimal("8.0"), 3, 1, 0, itemResults, TOPIC_ANALYSIS, "ready", now,
				"sent", new BigDecimal("8.0"), now, now, now,
				QUESTIONS, ANSWER_KEY, null, null);
		when(submissions.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(practiceRow));

		var student = mock(UserEntity.class);
		when(student.getId()).thenReturn(7L);
		when(student.getFullName()).thenReturn("Đinh Thị Mừng");
		when(student.getEmail()).thenReturn("mung@wisefi.vn");
		when(users.findById(7L)).thenReturn(Optional.of(student));
		when(conversations.findByStudentIdAndAttemptIdAndQuestionId(7L, 9001L, "__practice__"))
				.thenReturn(Optional.empty());

		var savedConv = new StudentAiConversationEntity(
				7L, 502L, 9001L, "__practice__", "PRACTICE", "Ôn tập cùng AI", "time management",
				"Ôn tập cá nhân hóa (Exam final): time management", now);
		setConversationId(savedConv, 99L);
		when(conversations.save(any())).thenAnswer(inv -> {
			StudentAiConversationEntity entity = inv.getArgument(0);
			if (entity.getId() == null) setConversationId(entity, 99L);
			return entity;
		});
		when(messages.findByConversationIdOrderByCreatedAtAscIdAsc(99L)).thenReturn(List.of());

		String worksheetJson = """
				{"title":"Ôn tập cá nhân hóa","questions":[
				  {"id":"p1","type":"FILL_IN_THE_BLANK","topic":"time management","instruction":"Chọn cụm từ thích hợp điền vào chỗ trống.","prompt":"Effective ____ helps students balance study and rest.","blankCount":1,"expectedAnswer":"time management","hint":"time management / financial hardship / peer pressure","starter":""},
				  {"id":"p2","type":"MULTIPLE_CHOICE","topic":"support","instruction":"Chọn đáp án đúng.","prompt":"Should be filtered out.","blankCount":1,"expectedAnswer":"A","hint":"","starter":""},
				  {"id":"p3","type":"SENTENCE_REWRITE","topic":"wish + past perfect","instruction":"Viết lại câu bắt đầu bằng \\"I wish...\\"","prompt":"I regret not checking my notes earlier.","blankCount":1,"expectedAnswer":"I wish I had checked my notes earlier.","hint":"Cấu trúc: wish + past perfect","starter":"I wish"}
				]}
				""";
		String groqPayload = mapper.writeValueAsString(Map.of(
				"choices", List.of(Map.of(
						"finish_reason", "stop",
						"message", Map.of("content", worksheetJson)))));

		server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().string(containsString("time management")))
				.andExpect(content().string(containsString("FILL_IN_THE_BLANK")))
				.andExpect(content().string(containsString("SENTENCE_REWRITE")))
				.andRespond(withSuccess(groqPayload, MediaType.APPLICATION_JSON));

		var result = service.askAssistant(7L, 502L, new StudentAiAssistantRequest("__practice__", null));

		assertEquals(99L, result.conversationId());
		assertEquals("PRACTICE", result.questionType());
		assertEquals("__practice__", result.questionId());
		assertEquals(2, result.worksheet().questions().size());
		assertEquals("FILL_IN_THE_BLANK", result.worksheet().questions().get(0).type());
		assertTrue(result.worksheet().questions().get(0).prompt().contains("(time management / financial hardship / peer pressure)"));
		assertEquals("time management / financial hardship / peer pressure", result.worksheet().questions().get(0).hint());
		assertEquals("SENTENCE_REWRITE", result.worksheet().questions().get(1).type());
		assertEquals("I wish", result.worksheet().questions().get(1).starter());
		assertEquals("Cấu trúc: wish + past perfect", result.worksheet().questions().get(1).hint());
		server.verify();
		server.reset();

		savedConv.updatePracticeWorksheet("""
				{"title":"Ôn tập cá nhân hóa","questions":[
				  {"id":"p1","type":"FILL_IN_THE_BLANK","topic":"time management","instruction":"Điền từ","prompt":"Effective ____ helps students balance study and rest.","options":{},"blankCount":1,"expectedAnswer":"time management"}
				]}
				""", now);
		when(conversations.findByStudentIdAndAttemptIdAndQuestionId(7L, 9001L, "__practice__"))
				.thenReturn(Optional.of(savedConv));

		String evalJson = """
				{"overallPerformance":"Bạn làm tốt phần từ vựng.","strongTopics":["time management"],"weakTopics":[],"suggestions":["Tiếp tục luyện viết câu."],
				"items":[{"questionId":"p1","status":"correct","correctAnswer":"weekly","explanation":"Chính xác.","examples":["I follow a weekly schedule."]}]}
				""";
		String evalPayload = mapper.writeValueAsString(Map.of(
				"choices", List.of(Map.of(
						"finish_reason", "stop",
						"message", Map.of("content", evalJson)))));

		server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withSuccess(evalPayload, MediaType.APPLICATION_JSON));

		var evaluated = service.submitPracticeWorksheet(7L, 502L, new SubmitAiPracticeRequest(Map.of("p1", "weekly")));
		assertEquals("correct", evaluated.evaluation().items().get(0).status());
		assertEquals("weekly", evaluated.evaluation().submittedAnswers().get("p1"));
		server.verify();
	}

	private static void setConversationId(StudentAiConversationEntity entity, long id) {
		try {
			var field = StudentAiConversationEntity.class.getDeclaredField("id");
			field.setAccessible(true);
			field.set(entity, id);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private static SubmissionRow row(String reviewStatus) {
		Instant now = Instant.parse("2026-12-29T02:00:00Z");
		return new SubmissionRow(
				502L, 101L, "ENG-10A · Tiếng Anh 10", "Lê Thanh Nam", "Exam final", "exam",
				9001L, "submitted", now.minusSeconds(1800), now, now, "ready",
				new BigDecimal("8.0"), 3, 1, 0, ITEM_RESULTS, TOPIC_ANALYSIS, "ready", now,
				reviewStatus, new BigDecimal("8.0"), now, now, "sent".equals(reviewStatus) ? now : null,
				QUESTIONS, ANSWER_KEY, null, null);
	}
}
