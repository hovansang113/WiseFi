package com.wisefi.api.progress.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.StudentProgressItem;
import com.wisefi.api.progress.repository.TeacherProgressRepository;
import com.wisefi.api.progress.repository.TeacherProgressRepository.AssignmentScoreRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.ClassroomRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.StudentAttemptRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.StudentEffectiveScoreRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.TopicPracticeRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TeacherProgressServiceTests {
	private static final long TEACHER_ID = 10L;
	private static final long CLASS_ID = 101L;
	private static final long ASSIGNMENT_ID = 501L;
	private static final Instant ASSIGNED_AT = Instant.parse("2026-12-20T08:00:00Z");
	private static final Instant SUBMITTED_AT = Instant.parse("2026-12-20T09:00:00Z");

	private TeacherProgressRepository repository;
	private TeacherProgressService service;

	@BeforeEach
	void setUp() {
		repository = mock(TeacherProgressRepository.class);
		ObjectMapper mapper = new ObjectMapper();
		service = new TeacherProgressService(repository,
				new AutomaticResultView(mapper, mock(GroqFeedbackClient.class)));
	}

	@Test
	void extractsComponentScoresWeakTopicsAndMatchesSelfPracticeStats() {
		when(repository.findClassroomForTeacher(TEACHER_ID, CLASS_ID))
				.thenReturn(Optional.of(new ClassroomRow(CLASS_ID, "ENG-10A · English 10A", 2)));
		when(repository.findAssignmentsForClass(TEACHER_ID, CLASS_ID))
				.thenReturn(List.of(assignment(ASSIGNMENT_ID, "Unit 4 Exam", "exam",
						ASSIGNED_AT, 1, 1, 1, 8.0)));
		AttemptResultEntity result = readyResult(9001L, "8.0", 8, 1, 1,
				itemResults("Grammar", "Tenses"));
		when(repository.findRosterAttemptsForAssignment(CLASS_ID, ASSIGNMENT_ID)).thenReturn(List.of(
				new StudentAttemptRow(7L, "Hồ Văn Tiết", 9001L, "submitted", SUBMITTED_AT, result),
				new StudentAttemptRow(8L, "Nguyễn Minh Anh", null, null, null, null)));
		when(repository.findSelfPracticeStatsByAssignment(ASSIGNMENT_ID)).thenReturn(List.of(
				new TopicPracticeRow(7L, " grammar ", 3, 2),
				new TopicPracticeRow(7L, "TENSES", 2, 0),
				new TopicPracticeRow(7L, "Vocabulary", 1, 1)));

		var response = service.getClassProgress(TEACHER_ID, CLASS_ID, null, "all", "default").orElseThrow();

		assertEquals("ENG-10A", response.classroom().displayCode());
		assertEquals("English 10A", response.classroom().name());
		assertEquals(2, response.classroom().studentCount());
		assertEquals(new BigDecimal("8.0"), response.kpis().classAverageScore());
		assertEquals(0, response.kpis().strugglingStudentCount());
		assertEquals(1, response.kpis().publishedAssignmentCount());
		assertEquals(1, response.assignments().size());
		assertEquals(new BigDecimal("8.0"), response.assignments().getFirst().averageScore());
		assertFalse(response.assignments().getFirst().aiDraftAverage());
		assertNull(response.assignments().getFirst().scoreDelta());
		assertNotNull(response.selectedAssignment());
		assertEquals(ASSIGNMENT_ID, response.selectedAssignment().id());

		Map<Long, StudentProgressItem> byStudent = response.students().stream()
				.collect(Collectors.toMap(StudentProgressItem::studentId, Function.identity()));
		StudentProgressItem practiced = byStudent.get(7L);
		assertEquals(new BigDecimal("8.0"), practiced.totalScore());
		assertEquals(2, practiced.componentScores().size());
		assertEquals("Reading", practiced.componentScores().get(0).label());
		assertEquals(4, practiced.componentScores().get(0).correct());
		assertEquals(5, practiced.componentScores().get(0).total());
		assertEquals("Writing", practiced.componentScores().get(1).label());
		assertEquals(3, practiced.componentScores().get(1).correct());
		assertEquals(5, practiced.componentScores().get(1).total());
		assertEquals(List.of("Grammar", "Tenses"), practiced.weakTopics());
		assertEquals(2, practiced.weakTopicCount());
		assertEquals(1, practiced.completedWeakTopicCount());
		assertEquals(3, practiced.selfPracticeCorrectCount());
		assertEquals(6, practiced.selfPracticeTotalCount());
		assertEquals("not_available", practiced.viewedStatus());
		assertFalse(practiced.needsSupport());

		StudentProgressItem notSubmitted = byStudent.get(8L);
		assertEquals("HV-008", notSubmitted.studentDisplayCode());
		assertNull(notSubmitted.totalScore());
		assertEquals("not_submitted", notSubmitted.submissionStatus());
		assertTrue(notSubmitted.componentScores().isEmpty());
		assertTrue(notSubmitted.weakTopics().isEmpty());
		assertEquals("not_available", notSubmitted.viewedStatus());
		assertFalse(notSubmitted.needsSupport());
	}

	@Test
	void needsSupportFollowsScoreBelowSixPointFiveOrTwoUnfinishedWeakTopics() {
		when(repository.findClassroomForTeacher(TEACHER_ID, CLASS_ID))
				.thenReturn(Optional.of(new ClassroomRow(CLASS_ID, "ENG-10A · English 10A", 4)));
		when(repository.findAssignmentsForClass(TEACHER_ID, CLASS_ID))
				.thenReturn(List.of(assignment(ASSIGNMENT_ID, "Unit 4 Exam", "exam",
						ASSIGNED_AT, 4, 4, 4, 7.5)));
		AttemptResultEntity lowScore = readyResult(9001L, "6.4", 8, 2, 0, itemResults());
		AttemptResultEntity twoWeak = readyResult(9002L, "8.0", 8, 2, 0, itemResults("Grammar", "Tenses"));
		AttemptResultEntity oneRemaining = readyResult(9003L, "8.0", 8, 2, 0, itemResults("Grammar", "Tenses"));
		AttemptResultEntity highScore = readyResult(9004L, "8.0", 10, 0, 0, itemResults());
		when(repository.findRosterAttemptsForAssignment(CLASS_ID, ASSIGNMENT_ID)).thenReturn(List.of(
				new StudentAttemptRow(7L, "A", 9001L, "submitted", SUBMITTED_AT, lowScore),
				new StudentAttemptRow(8L, "B", 9002L, "submitted", SUBMITTED_AT, twoWeak),
				new StudentAttemptRow(9L, "C", 9003L, "submitted", SUBMITTED_AT, oneRemaining),
				new StudentAttemptRow(10L, "D", 9004L, "submitted", SUBMITTED_AT, highScore)));
		when(repository.findSelfPracticeStatsByAssignment(ASSIGNMENT_ID)).thenReturn(List.of(
				new TopicPracticeRow(9L, "  grammar ", 1, 1)));

		var response = service.getClassProgress(TEACHER_ID, CLASS_ID, null, "all", "default").orElseThrow();

		Map<Long, StudentProgressItem> byStudent = response.students().stream()
				.collect(Collectors.toMap(StudentProgressItem::studentId, Function.identity()));
		assertTrue(byStudent.get(7L).needsSupport());
		assertTrue(byStudent.get(8L).needsSupport());
		assertFalse(byStudent.get(9L).needsSupport());
		assertEquals(1, byStudent.get(9L).completedWeakTopicCount());
		assertEquals(1, byStudent.get(9L).weakTopicCount() - byStudent.get(9L).completedWeakTopicCount());
		assertFalse(byStudent.get(10L).needsSupport());
		assertEquals(2, response.kpis().strugglingStudentCount());
		assertEquals(2, response.selectedAssignment().strugglingCount());
	}

	@Test
	void computesTrendAndStudentScoreDeltaAgainstPreviousAssignmentOfSameMode() {
		AssignmentScoreRow older = assignment(500L, "Unit 3 Exam", "exam",
				Instant.parse("2026-12-10T08:00:00Z"), 1, 1, 1, 7.0);
		AssignmentScoreRow practice = assignment(499L, "Practice Unit 4", "practice",
				Instant.parse("2026-12-12T08:00:00Z"), 1, 1, 1, 6.0);
		AssignmentScoreRow newer = assignment(ASSIGNMENT_ID, "Unit 4 Exam", "exam",
				ASSIGNED_AT, 1, 0, 0, 8.0);
		when(repository.findClassroomForTeacher(TEACHER_ID, CLASS_ID))
				.thenReturn(Optional.of(new ClassroomRow(CLASS_ID, "ENG-10A · English 10A", 1)));
		when(repository.findAssignmentsForClass(TEACHER_ID, CLASS_ID))
				.thenReturn(List.of(newer, practice, older));
		when(repository.findRosterAttemptsForAssignment(CLASS_ID, ASSIGNMENT_ID)).thenReturn(List.of(
				new StudentAttemptRow(7L, "Hồ Văn Tiết", 9001L, "submitted", SUBMITTED_AT,
						readyResult(9001L, "8.0", 8, 2, 0, itemResults()))));
		when(repository.findSelfPracticeStatsByAssignment(ASSIGNMENT_ID)).thenReturn(List.of());
		when(repository.findEffectiveScoresForAssignment(500L)).thenReturn(List.of(
				new StudentEffectiveScoreRow(7L, new BigDecimal("7.5"))));

		var response = service.getClassProgress(TEACHER_ID, CLASS_ID, ASSIGNMENT_ID, "all", "default").orElseThrow();

		assertEquals(3, response.assignments().size());
		assertEquals(ASSIGNMENT_ID, response.assignments().get(0).id());
		assertEquals(new BigDecimal("1.0"), response.assignments().get(0).scoreDelta());
		assertTrue(response.assignments().get(0).aiDraftAverage());
		assertEquals(500L, response.assignments().get(2).id());
		assertNull(response.assignments().get(2).scoreDelta());
		assertEquals(new BigDecimal("5.0"), response.assignments().get(0).averageScore()
				.add(new BigDecimal("-3.0")));
		StudentProgressItem student = response.students().getFirst();
		assertEquals(new BigDecimal("8.0"), student.totalScore());
		assertEquals(new BigDecimal("0.5"), student.scoreDelta());
		assertEquals(new BigDecimal("7.0"), response.kpis().classAverageScore());
		assertEquals(2, response.kpis().publishedAssignmentCount());
	}

	@Test
	void filtersStrugglingStudentsAndSortsByScoreOrWeakTopics() {
		when(repository.findClassroomForTeacher(TEACHER_ID, CLASS_ID))
				.thenReturn(Optional.of(new ClassroomRow(CLASS_ID, "ENG-10A · English 10A", 4)));
		when(repository.findAssignmentsForClass(TEACHER_ID, CLASS_ID))
				.thenReturn(List.of(assignment(ASSIGNMENT_ID, "Unit 4 Exam", "exam",
						ASSIGNED_AT, 3, 3, 3, 6.5)));
		when(repository.findRosterAttemptsForAssignment(CLASS_ID, ASSIGNMENT_ID)).thenReturn(List.of(
				new StudentAttemptRow(1L, "An", 9001L, "submitted", SUBMITTED_AT,
						readyResult(9001L, "8.0", 10, 0, 0, itemResults())),
				new StudentAttemptRow(2L, "Bình", 9002L, "submitted", SUBMITTED_AT,
						readyResult(9002L, "5.6", 6, 4, 0, itemResults("Grammar", "Tenses"))),
				new StudentAttemptRow(3L, "Chi", 9003L, "submitted", SUBMITTED_AT,
						readyResult(9003L, "6.0", 6, 4, 0, itemResults("Grammar"))),
				new StudentAttemptRow(4L, "Dũng", null, null, null, null)));
		when(repository.findSelfPracticeStatsByAssignment(ASSIGNMENT_ID)).thenReturn(List.of());

		var struggling = service.getClassProgress(TEACHER_ID, CLASS_ID, null, "struggling", "default").orElseThrow();
		assertEquals(List.of("Bình", "Chi"), struggling.students().stream()
				.map(StudentProgressItem::studentName).toList());
		assertEquals(2, struggling.kpis().strugglingStudentCount());
		assertEquals(2, struggling.selectedAssignment().strugglingCount());

		var byScore = service.getClassProgress(TEACHER_ID, CLASS_ID, null, "all", "score_asc").orElseThrow();
		assertEquals(List.of("Bình", "Chi", "An", "Dũng"), byScore.students().stream()
				.map(StudentProgressItem::studentName).toList());

		var byWeak = service.getClassProgress(TEACHER_ID, CLASS_ID, null, "all", "weak_topics_desc").orElseThrow();
		assertEquals(List.of("Bình", "Chi", "An", "Dũng"), byWeak.students().stream()
				.map(StudentProgressItem::studentName).toList());

		var invalidFilter = assertThrows(ResponseStatusException.class,
				() -> service.getClassProgress(TEACHER_ID, CLASS_ID, null, "unknown", "default"));
		assertEquals(HttpStatus.BAD_REQUEST, invalidFilter.getStatusCode());
		var invalidSort = assertThrows(ResponseStatusException.class,
				() -> service.getClassProgress(TEACHER_ID, CLASS_ID, null, "all", "unknown"));
		assertEquals(HttpStatus.BAD_REQUEST, invalidSort.getStatusCode());
	}

	@Test
	void viewedStatusMatchesStudentVisibilityForExamAndPractice() {
		when(repository.findClassroomForTeacher(TEACHER_ID, CLASS_ID))
				.thenReturn(Optional.of(new ClassroomRow(CLASS_ID, "ENG-10A · English 10A", 3)));
		when(repository.findAssignmentsForClass(TEACHER_ID, CLASS_ID))
				.thenReturn(List.of(
						assignment(ASSIGNMENT_ID, "Unit 4 Exam", "exam", ASSIGNED_AT, 3, 2, 2, 8.0),
						assignment(502L, "Practice 1", "practice", ASSIGNED_AT, 1, 0, 0, 8.5)));

		AttemptResultEntity examPending = readyResult(9001L, "8.0", 8, 2, 0, itemResults());
		ReflectionTestUtils.setField(examPending, "reviewStatus", "pending_review");

		AttemptResultEntity examSentUnviewed = readyResult(9002L, "8.5", 8, 2, 0, itemResults());
		ReflectionTestUtils.setField(examSentUnviewed, "reviewStatus", "sent");

		AttemptResultEntity examSentViewed = readyResult(9003L, "9.0", 9, 1, 0, itemResults());
		ReflectionTestUtils.setField(examSentViewed, "reviewStatus", "sent");
		ReflectionTestUtils.setField(examSentViewed, "resultsViewedAt", Instant.parse("2026-12-20T10:00:00Z"));

		when(repository.findRosterAttemptsForAssignment(CLASS_ID, ASSIGNMENT_ID)).thenReturn(List.of(
				new StudentAttemptRow(7L, "Pending", 9001L, "submitted", SUBMITTED_AT, examPending),
				new StudentAttemptRow(8L, "Sent Unviewed", 9002L, "submitted", SUBMITTED_AT, examSentUnviewed),
				new StudentAttemptRow(9L, "Sent Viewed", 9003L, "submitted", SUBMITTED_AT, examSentViewed)));
		when(repository.findSelfPracticeStatsByAssignment(ASSIGNMENT_ID)).thenReturn(List.of());

		var examResponse = service.getClassProgress(TEACHER_ID, CLASS_ID, ASSIGNMENT_ID, "all", "default").orElseThrow();
		Map<Long, StudentProgressItem> examByStudent = examResponse.students().stream()
				.collect(Collectors.toMap(StudentProgressItem::studentId, Function.identity()));
		assertEquals("not_available", examByStudent.get(7L).viewedStatus());
		assertEquals("not_yet", examByStudent.get(8L).viewedStatus());
		assertEquals("viewed", examByStudent.get(9L).viewedStatus());

		AttemptResultEntity practiceReady = readyResult(9004L, "8.5", 8, 2, 0, itemResults());
		when(repository.findRosterAttemptsForAssignment(CLASS_ID, 502L)).thenReturn(List.of(
				new StudentAttemptRow(7L, "Practice Ready", 9004L, "submitted", SUBMITTED_AT, practiceReady)));
		when(repository.findSelfPracticeStatsByAssignment(502L)).thenReturn(List.of());

		var practiceResponse = service.getClassProgress(TEACHER_ID, CLASS_ID, 502L, "all", "default").orElseThrow();
		assertEquals("not_yet", practiceResponse.students().getFirst().viewedStatus());
	}

	private static AssignmentScoreRow assignment(
			long id, String title, String mode, Instant assignedAt,
			long gradedCount, long approvedOrSentCount, long sentCount, Double averageScore) {
		return new AssignmentScoreRow(id, title, mode, assignedAt,
				gradedCount, approvedOrSentCount, sentCount, averageScore);
	}

	private static AttemptResultEntity readyResult(
			long attemptId, String score, int correct, int incorrect, int blank, String itemResults) {
		return new AttemptResultEntity(attemptId, new BigDecimal(score), correct, incorrect, blank,
				itemResults, SUBMITTED_AT, true);
	}

	private static String itemResults(String... weakTopics) {
		String topicEntries = Arrays.stream(weakTopics)
				.map(label -> "{\"label\":\"" + label
						+ "\",\"correct\":0,\"incorrect\":1,\"blank\":0,\"review\":0}")
				.collect(Collectors.joining(","));
		if (!topicEntries.isEmpty()) {
			topicEntries += ",";
		}
		topicEntries += "{\"label\":\"Vocabulary\",\"correct\":3,\"incorrect\":0,\"blank\":0,\"review\":0}";
		return "{\"version\":1,\"reviewCount\":0,\"possiblePoints\":10,"
				+ "\"sections\":[{\"label\":\"Reading\",\"correct\":4,\"incorrect\":1,\"blank\":0,\"review\":0},"
				+ "{\"label\":\"Writing\",\"correct\":3,\"incorrect\":1,\"blank\":1,\"review\":0}],"
				+ "\"topics\":[" + topicEntries + "],\"items\":{}}";
	}
}
