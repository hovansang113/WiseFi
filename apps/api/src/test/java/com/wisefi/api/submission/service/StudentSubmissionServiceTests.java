package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import com.wisefi.api.submission.repository.StudentSubmissionRepository;
import com.wisefi.api.submission.repository.StudentSubmissionRepository.ReleasedResultRow;
import com.wisefi.api.submission.repository.StudentSubmissionRepository.SubmissionRow;
import com.wisefi.api.attempt.service.AttemptFinalizationService;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.grading.service.AutomaticResultView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StudentSubmissionServiceTests {
	private static final String QUESTIONS = """
			[{"id":"q1","type":"MULTIPLE_CHOICE"},{"id":"q2","type":"WORD_ORDER"},{"id":"q3","type":"ESSAY"}]
			""";
	private static final String ANSWER_KEY = """
			{"q1":"A","q2":"We went home.","q3":"Sample essay"}
			""";
	private StudentSubmissionRepository repository;
	private StudentSubmissionService service;

	@BeforeEach
	void setUp() {
		repository = mock(StudentSubmissionRepository.class);
		var mapper = new ObjectMapper();
		service = new StudentSubmissionService(repository, mapper, mock(AttemptFinalizationService.class),
				new AutomaticResultView(mapper, mock(GroqFeedbackClient.class)));
	}

	@Test
	void manualSubmissionShowsSuccessfullySubmittedAndHidesAiDraftScoresWhileWaitingForTeacher() {
		Instant submittedAt = Instant.parse("2026-12-24T04:15:00Z");
		var row = new SubmissionRow(
				504L,
				102L,
				"IELTS-F1 · IELTS Foundation",
				"Lê Thanh Nam",
				"Mock Test Week 3",
				"exam",
				9003L,
				"submitted",
				Instant.parse("2026-12-24T03:30:00Z"),
				Instant.parse("2026-12-24T04:15:00Z"),
				submittedAt,
				"ready",
				new BigDecimal("7.8"),
				15,
				5,
				0,
				"{\"q1\":{\"draftScore\":7.8,\"comment\":\"AI draft comment\"}}",
				"[{\"topic\":\"Grammar\",\"accuracy\":0.75}]",
				"waiting",
				null,
				"approved",
				new BigDecimal("8.1"),
				null,
				null,
				null,
				QUESTIONS,
				ANSWER_KEY
		);
		when(repository.findSubmissionForStudent(7L, 504L)).thenReturn(Optional.of(row));

		var status = service.getSubmissionStatus(7L, 504L).orElseThrow();

		assertEquals("submitted", status.submissionState());
		assertEquals("Successfully Submitted", status.headlineStatus());
		assertEquals("Waiting for teacher to review results", status.reviewStatusMessage());
		assertEquals(submittedAt, status.submittedAt());
		assertFalse(status.autoSubmitted());
		assertFalse(status.teacherApproved());
		assertNull(status.publishedScore());
		assertNull(status.correctCount());
		assertNull(status.incorrectCount());
		assertNull(status.blankCount());
		assertNull(status.publishedItemResults());
		assertNull(status.publishedTopicAnalysis());
		assertTrue(status.correctAnswers().isEmpty());
	}

	@Test
	void timedOutAttemptShowsAutoSubmittedWithCutoffTimestampAndStillHidesUnreviewedDraft() {
		Instant cutoffAt = Instant.parse("2026-12-24T05:00:00Z");
		Instant submittedAt = Instant.parse("2026-12-24T05:00:01Z");
		var row = new SubmissionRow(
				506L,
				101L,
				"ENG-10A · Tiếng Anh 10",
				"Đinh Thị Mừng",
				"Timed Unit 5 Exam",
				"exam",
				9005L,
				"timed_out",
				Instant.parse("2026-12-24T04:30:00Z"),
				cutoffAt,
				submittedAt,
				"queued",
				new BigDecimal("6.5"),
				null,
				null,
				null,
				null,
				null,
				"waiting",
				null,
				"pending_review",
				null,
				null,
				null,
				null,
				QUESTIONS,
				null
		);
		when(repository.findSubmissionForStudent(7L, 506L)).thenReturn(Optional.of(row));

		var status = service.getSubmissionStatus(7L, 506L).orElseThrow();

		assertEquals("auto_submitted", status.submissionState());
		assertEquals("Time's up — Assignment auto-submitted", status.headlineStatus());
		assertEquals("Waiting for teacher to review results", status.reviewStatusMessage());
		assertTrue(status.autoSubmitted());
		assertEquals(cutoffAt, status.cutoffAt());
		assertEquals(submittedAt, status.submittedAt());
		assertNull(status.publishedScore());
		assertTrue(status.correctAnswers().isEmpty());
	}

	@Test
	void teacherApprovedSubmissionTransitionsToResultsAvailableWithDetailedBreakdown() {
		Instant submittedAt = Instant.parse("2026-12-23T09:00:00Z");
		Instant gradedAt = Instant.parse("2026-12-24T02:00:00Z");
		var row = new SubmissionRow(
				502L,
				101L,
				"ENG-10A · Tiếng Anh 10",
				"Đinh Thị Mừng",
				"Dream Volunteer Project",
				"exam",
				9001L,
				"submitted",
				Instant.parse("2026-12-23T08:30:00Z"),
				null,
				submittedAt,
				"ready",
				new BigDecimal("8.54"),
				8,
				2,
				0,
				"{\"q1\":{\"correct\":true,\"feedback\":\"Strong thesis and clear examples.\"}}",
				"[{\"topic\":\"Coherence\",\"mastery\":\"strong\"}]",
				"ready",
				gradedAt,
				"sent",
				new BigDecimal("9.2"),
				gradedAt,
				gradedAt,
				gradedAt,
				QUESTIONS,
				ANSWER_KEY
		);
		when(repository.findSubmissionForStudent(7L, 502L)).thenReturn(Optional.of(row));

		var status = service.getSubmissionStatus(7L, 502L).orElseThrow();

		assertEquals("results_available", status.submissionState());
		assertEquals("Results Available", status.headlineStatus());
		assertTrue(status.teacherApproved());
		assertEquals(new BigDecimal("9.2"), status.publishedScore());
		assertEquals(8, status.correctCount());
		assertEquals(2, status.incorrectCount());
		assertEquals(0, status.blankCount());
		assertEquals(gradedAt, status.gradedAt());
		assertNotNull(status.publishedItemResults());
		assertNotNull(status.publishedTopicAnalysis());
		assertEquals(Map.of("q1", "A", "q2", "We went home."), status.correctAnswers());
	}

	@Test
	void weakTopicsAggregatesOnlyWeakTopicsFromReleasedResults() {
		Instant now = Instant.parse("2026-12-29T02:00:00Z");
		var row = new ReleasedResultRow(
				502L, 101L, "ENG-10A · Tiếng Anh 10", "Exam final", "exam",
				new BigDecimal("7.5"), 3, 1, 0,
				"""
				{"version":1,"reviewCount":0,"possiblePoints":10,"sections":[],
				"topics":[{"label":"Grammar","correct":2,"incorrect":0,"blank":0,"review":0},
				          {"label":"Past Simple","correct":1,"incorrect":1,"blank":0,"review":0}],
				"items":{"q1":{"status":"correct","topic":"Grammar"},"q2":{"status":"incorrect","topic":"Past Simple"}}}
				""",
				"[{\"topic\":\"Past Simple\",\"observation\":\"Chưa chia động từ quá khứ.\",\"recommendation\":\"Ôn bảng động từ bất quy tắc.\"}]",
				"ready", now, now, now);
		when(repository.findReleasedResultsForStudent(7L)).thenReturn(java.util.List.of(row));

		var response = service.getWeakTopics(7L);

		assertEquals(1, response.weakTopics().size());
		assertEquals("Past Simple", response.weakTopics().get(0).topic());
		assertEquals(1, response.weakTopics().get(0).incorrectCount());
		assertEquals("Chưa chia động từ quá khứ.", response.weakTopics().get(0).explanation());
		assertEquals(java.util.List.of("q2"), response.weakTopics().get(0).references().get(0).questionIds());
	}
}
