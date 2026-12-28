package com.wisefi.api.progress.repository;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.wisefi.api.attempt.repository.AttemptResultRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-teacher-progress-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:teacher-progress-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class TeacherProgressRepositoryTests {
	@Autowired
	private TeacherProgressRepository repository;

	@Autowired
	private AttemptResultRepository attemptResultRepository;

	@PersistenceContext
	private EntityManager entityManager;

	private long teacherId;
	private long otherTeacherId;
	private long classId;
	private long olderAssignmentId;
	private long newAssignmentId;
	private long s1;
	private long s2;
	private long s3;
	private long s4;
	private long a1AttemptId;
	private long a2AttemptId;

	@DynamicPropertySource
	static void configureJwtSecret(DynamicPropertyRegistry registry) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		registry.add("wisefi.jwt.secret", () -> Base64.getEncoder().encodeToString(key));
	}

	@BeforeEach
	void seedFixtures() {
		teacherId = insertUser("teacher@wisefi.vn", "Đinh Thị Mừng", "teacher");
		otherTeacherId = insertUser("other@wisefi.vn", "Giáo viên khác", "teacher");
		s1 = insertUser("s1@wisefi.vn", "Hồ Văn Tiết", "student");
		s2 = insertUser("s2@wisefi.vn", "Nguyễn Minh Anh", "student");
		s3 = insertUser("s3@wisefi.vn", "Trần Quốc Bảo", "student");
		s4 = insertUser("s4@wisefi.vn", "Lê Thị Thu Hà", "student");

		classId = insertClassroom(teacherId, "ENG-10A · English 10A", "code-1");
		insertMember(classId, s1);
		insertMember(classId, s2);
		insertMember(classId, s3);
		insertMember(classId, s4);

		long examId = insertExam(teacherId);
		long olderVersionId = insertExamVersion(examId, 1, "Unit 3 Exam");
		long newVersionId = insertExamVersion(examId, 2, "Unit 4 Exam");
		olderAssignmentId = insertAssignment(classId, olderVersionId, teacherId,
				"exam", Instant.parse("2026-12-18T08:00:00Z"));
		newAssignmentId = insertAssignment(classId, newVersionId, teacherId,
				"exam", Instant.parse("2026-12-19T08:00:00Z"));

		// Older exam: s1 submitted with sent result 7.5, not viewed yet.
		long a1 = insertAttempt(olderAssignmentId, classId, s1, "submitted",
				Instant.parse("2026-12-18T09:00:00Z"));
		a1AttemptId = a1;
		insertResult(a1, "ready", "sent", new BigDecimal("7.500"), new BigDecimal("7.500"),
				new BigDecimal("7.500"), null);

		// Newer exam: s1 submitted/result ready with score 8.0; s2 submitted sent score 6.0;
		// s3 has no attempt; s4 is still in progress.
		a2AttemptId = insertAttempt(newAssignmentId, classId, s1, "submitted",
				Instant.parse("2026-12-19T09:00:00Z"));
		insertResult(a2AttemptId, "ready", "pending_review", null, new BigDecimal("8.000"),
				new BigDecimal("8.000"), Instant.parse("2026-12-19T10:00:00Z"));
		long a3 = insertAttempt(newAssignmentId, classId, s2, "submitted",
				Instant.parse("2026-12-19T09:10:00Z"));
		insertResult(a3, "ready", "sent", null, new BigDecimal("6.000"),
				new BigDecimal("6.000"), null);
		insertAttempt(newAssignmentId, classId, s4, "in_progress", null);

		// Self-practice rows for s1 on the newer exam.
		insertSelfPractice(a2AttemptId, s1, newAssignmentId, "Grammar", true);
		insertSelfPractice(a2AttemptId, s1, newAssignmentId, "Grammar", true);
		insertSelfPractice(a2AttemptId, s1, newAssignmentId, "Tenses", false);

		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void loadsClassroomScopedToTeacher() {
		var row = repository.findClassroomForTeacher(teacherId, classId).orElseThrow();
		assertThat(row.id()).isEqualTo(classId);
		assertThat(row.rawName()).isEqualTo("ENG-10A · English 10A");
		assertThat(row.studentCount()).isEqualTo(4);
		assertThat(repository.findClassroomForTeacher(otherTeacherId, classId)).isEmpty();
	}

	@Test
	void loadsAssignmentsWithScoreCountsAveragesAndOrder() {
		List<TeacherProgressRepository.AssignmentScoreRow> rows =
				repository.findAssignmentsForClass(teacherId, classId);

		assertThat(rows).hasSize(2);
		var newest = rows.getFirst();
		assertThat(newest.id()).isEqualTo(newAssignmentId);
		assertThat(newest.title()).isEqualTo("Unit 4 Exam");
		assertThat(newest.mode()).isEqualTo("exam");
		assertThat(newest.assignedAt()).isEqualTo(Instant.parse("2026-12-19T08:00:00Z"));
		assertThat(newest.gradedCount()).isEqualTo(2);
		assertThat(newest.approvedOrSentCount()).isEqualTo(1);
		assertThat(newest.sentCount()).isEqualTo(1);
		assertThat(newest.averageScore()).isCloseTo(7.0, within(0.001));

		var older = rows.getLast();
		assertThat(older.id()).isEqualTo(olderAssignmentId);
		assertThat(older.gradedCount()).isEqualTo(1);
		assertThat(older.sentCount()).isEqualTo(1);
		assertThat(older.averageScore()).isCloseTo(7.5, within(0.001));

		assertThat(repository.findAssignmentsForClass(otherTeacherId, classId)).isEmpty();
	}

	@Test
	void rosterIncludesStudentsWithoutAttemptsAndLeftJoinsResult() {
		var rows = repository.findRosterAttemptsForAssignment(classId, newAssignmentId);

		assertThat(rows).hasSize(4);
		assertThat(rows).extracting(TeacherProgressRepository.StudentAttemptRow::studentId)
				.containsExactlyInAnyOrder(s1, s2, s3, s4);

		var s1Row = rows.stream().filter(row -> row.studentId() == s1).findFirst().orElseThrow();
		assertThat(s1Row.studentName()).isEqualTo("Hồ Văn Tiết");
		assertThat(s1Row.attemptId()).isEqualTo(a2AttemptId);
		assertThat(s1Row.attemptStatus()).isEqualTo("submitted");
		assertThat(s1Row.result()).isNotNull();
		assertThat(s1Row.result().getScore()).isEqualByComparingTo(new BigDecimal("8.000"));
		assertThat(s1Row.result().getResultsViewedAt()).isEqualTo(Instant.parse("2026-12-19T10:00:00Z"));

		var s3Row = rows.stream().filter(row -> row.studentId() == s3).findFirst().orElseThrow();
		assertThat(s3Row.attemptId()).isNull();
		assertThat(s3Row.result()).isNull();

		var s4Row = rows.stream().filter(row -> row.studentId() == s4).findFirst().orElseThrow();
		assertThat(s4Row.attemptStatus()).isEqualTo("in_progress");
		assertThat(s4Row.result()).isNull();
	}

	@Test
	void effectiveScoresUseTeacherThenScoreThenAiDraftAndOnlyFinalizedAttempts() {
		var rows = repository.findEffectiveScoresForAssignment(newAssignmentId);

		assertThat(rows).hasSize(2);
		assertThat(rows).extracting(TeacherProgressRepository.StudentEffectiveScoreRow::studentId)
				.containsExactlyInAnyOrder(s1, s2);
		assertThat(rows.stream().filter(row -> row.studentId() == s1).findFirst().orElseThrow().effectiveScore())
				.isEqualByComparingTo(new BigDecimal("8.000"));
		assertThat(rows.stream().filter(row -> row.studentId() == s2).findFirst().orElseThrow().effectiveScore())
				.isEqualByComparingTo(new BigDecimal("6.000"));
	}

	@Test
	void selfPracticeStatsGroupByStudentAndTopicWithCorrectCounts() {
		var rows = repository.findSelfPracticeStatsByAssignment(newAssignmentId);

		assertThat(rows).hasSize(2);
		var grammar = rows.stream().filter(row -> "Grammar".equals(row.topicLabel())).findFirst().orElseThrow();
		assertThat(grammar.studentId()).isEqualTo(s1);
		assertThat(grammar.totalAttempts()).isEqualTo(2);
		assertThat(grammar.correctAttempts()).isEqualTo(2);

		var tenses = rows.stream().filter(row -> "Tenses".equals(row.topicLabel())).findFirst().orElseThrow();
		assertThat(tenses.totalAttempts()).isEqualTo(1);
		assertThat(tenses.correctAttempts()).isEqualTo(0);
	}

	@Test
	void markResultsViewedIfUnsetOnlySetsTimestampOnce() {
		Instant firstViewedAt = Instant.parse("2026-12-21T08:00:00Z");
		int firstUpdate = attemptResultRepository.markResultsViewedIfUnset(a1AttemptId, firstViewedAt);
		entityManager.flush();
		entityManager.clear();

		assertThat(firstUpdate).isEqualTo(1);
		var result = attemptResultRepository.findById(a1AttemptId).orElseThrow();
		assertThat(result.getResultsViewedAt()).isEqualTo(firstViewedAt);

		Instant secondViewedAt = Instant.parse("2026-12-22T08:00:00Z");
		int secondUpdate = attemptResultRepository.markResultsViewedIfUnset(a1AttemptId, secondViewedAt);
		entityManager.flush();
		entityManager.clear();

		assertThat(secondUpdate).isZero();
		var unchanged = attemptResultRepository.findById(a1AttemptId).orElseThrow();
		assertThat(unchanged.getResultsViewedAt()).isEqualTo(firstViewedAt);
	}

	private long insertUser(String email, String fullName, String role) {
		entityManager.createNativeQuery("""
				INSERT INTO users (email, full_name, password_hash, role, status)
				VALUES (?, ?, 'hash', ?, 'active')
				""")
				.setParameter(1, email)
				.setParameter(2, fullName)
				.setParameter(3, role)
				.executeUpdate();
		return lastInsertId("users");
	}

	private long insertClassroom(long teacherId, String name, String joinCodeHash) {
		entityManager.createNativeQuery("""
				INSERT INTO classrooms (teacher_id, name, join_code_hash)
				VALUES (?, ?, ?)
				""")
				.setParameter(1, teacherId)
				.setParameter(2, name)
				.setParameter(3, joinCodeHash)
				.executeUpdate();
		return lastInsertId("classrooms");
	}

	private void insertMember(long classroomId, long studentId) {
		entityManager.createNativeQuery("""
				INSERT INTO classroom_members (classroom_id, student_id)
				VALUES (?, ?)
				""")
				.setParameter(1, classroomId)
				.setParameter(2, studentId)
				.executeUpdate();
	}

	private long insertExam(long ownerTeacherId) {
		entityManager.createNativeQuery("INSERT INTO exams (owner_teacher_id) VALUES (?)")
				.setParameter(1, ownerTeacherId)
				.executeUpdate();
		return lastInsertId("exams");
	}

	private long insertExamVersion(long examId, int versionNo, String title) {
		entityManager.createNativeQuery("""
				INSERT INTO exam_versions (exam_id, version_no, title)
				VALUES (?, ?, ?)
				""")
				.setParameter(1, examId)
				.setParameter(2, versionNo)
				.setParameter(3, title)
				.executeUpdate();
		return lastInsertId("exam_versions");
	}

	private long insertAssignment(long classroomId, long examVersionId, long assignedBy,
			String mode, Instant assignedAt) {
		entityManager.createNativeQuery("""
				INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, duration_seconds, assigned_at)
				VALUES (?, ?, ?, ?, 1800, ?)
				""")
				.setParameter(1, classroomId)
				.setParameter(2, examVersionId)
				.setParameter(3, assignedBy)
				.setParameter(4, mode)
				.setParameter(5, assignedAt)
				.executeUpdate();
		return lastInsertId("assignments");
	}

	private long insertAttempt(long assignmentId, long classroomId, long studentId, String status, Instant submittedAt) {
		entityManager.createNativeQuery("""
				INSERT INTO attempts (assignment_id, classroom_id, student_id, status, submitted_at)
				VALUES (?, ?, ?, ?, ?)
				""")
				.setParameter(1, assignmentId)
				.setParameter(2, classroomId)
				.setParameter(3, studentId)
				.setParameter(4, status)
				.setParameter(5, submittedAt)
				.executeUpdate();
		return lastInsertId("attempts");
	}

	private void insertResult(long attemptId, String gradingStatus, String reviewStatus,
			BigDecimal aiDraftScore, BigDecimal teacherScore, BigDecimal score, Instant resultsViewedAt) {
		entityManager.createNativeQuery("""
				INSERT INTO attempt_results (attempt_id, grading_status, review_status, ai_draft_score, teacher_score,
					score, results_viewed_at)
				VALUES (?, ?, ?, ?, ?, ?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, gradingStatus)
				.setParameter(3, reviewStatus)
				.setParameter(4, aiDraftScore)
				.setParameter(5, teacherScore)
				.setParameter(6, score)
				.setParameter(7, resultsViewedAt)
				.executeUpdate();
	}

	private void insertSelfPractice(long attemptId, long studentId, long assignmentId,
			String topicLabel, boolean correct) {
		entityManager.createNativeQuery("""
				INSERT INTO student_self_practice_attempts (attempt_id, student_id, assignment_id, topic_label, is_correct)
				VALUES (?, ?, ?, ?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, studentId)
				.setParameter(3, assignmentId)
				.setParameter(4, topicLabel)
				.setParameter(5, correct)
				.executeUpdate();
	}

	private long lastInsertId(String tableName) {
		return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM " + tableName)
				.getSingleResult()).longValue();
	}
}
