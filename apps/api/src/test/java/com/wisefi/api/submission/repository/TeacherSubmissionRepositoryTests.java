package com.wisefi.api.submission.repository;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-teacher-submissions-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:teacher-submissions-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class TeacherSubmissionRepositoryTests {
	@Autowired
	private TeacherSubmissionRepository repository;

	@PersistenceContext
	private EntityManager entityManager;

	private long teacherId;
	private long otherTeacherId;
	private long classId;
	private long assignmentId;
	private long attemptPendingId;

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
		long s1 = insertUser("s1@wisefi.vn", "Hồ Văn Tiết", "student");
		long s2 = insertUser("s2@wisefi.vn", "Nguyễn Minh Anh", "student");
		long s3 = insertUser("s3@wisefi.vn", "Trần Quốc Bảo", "student");
		long s4 = insertUser("s4@wisefi.vn", "Lê Thị Thu Hà", "student");

		classId = insertClassroom(teacherId, "ENG-10A · English 10A", "code-1");
		insertMember(classId, s1);
		insertMember(classId, s2);
		insertMember(classId, s3);
		insertMember(classId, s4);

		long examId = insertExam(teacherId);
		long versionId = insertExamVersion(examId, 1, "Unit 4 Exam");
		assignmentId = insertAssignment(classId, versionId, teacherId, "exam", 1800);

		// s1: no attempt_results row -> ai_processing
		insertAttempt(assignmentId, classId, s1, "submitted", Instant.parse("2026-12-20T09:05:00Z"));
		// s2: pending_review + 2 proctor events (must not duplicate submission row)
		attemptPendingId = insertAttempt(assignmentId, classId, s2, "submitted", Instant.parse("2026-12-20T09:06:00Z"));
		insertResult(attemptPendingId, "ready", "pending_review", new BigDecimal("8.500"), null, null);
		insertProctorEvent(attemptPendingId, "tab_hidden", Instant.parse("2026-12-20T09:01:00Z"));
		insertProctorEvent(attemptPendingId, "tab_visible", Instant.parse("2026-12-20T09:01:04Z"));
		// s3: approved
		long a3 = insertAttempt(assignmentId, classId, s3, "submitted", Instant.parse("2026-12-20T09:07:00Z"));
		insertResult(a3, "ready", "approved", new BigDecimal("9.000"), new BigDecimal("9.000"), new BigDecimal("9.000"));
		// s4: sent
		long a4 = insertAttempt(assignmentId, classId, s4, "submitted", Instant.parse("2026-12-20T09:08:00Z"));
		insertResult(a4, "ready", "sent", new BigDecimal("8.800"), new BigDecimal("8.500"), new BigDecimal("8.500"));

		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void countsAndFiltersAllFourReviewStatusesWithoutRowDuplication() {
		assertThat(repository.findClassroomForTeacher(teacherId, classId)).isPresent();
		assertThat(repository.findClassroomForTeacher(otherTeacherId, classId)).isEmpty();
		assertThat(repository.findAssignmentForTeacher(otherTeacherId, classId, assignmentId)).isEmpty();

		var counts = repository.countSubmissionsByStatus(assignmentId);
		assertThat(counts.all()).isEqualTo(4);
		assertThat(counts.aiProcessing()).isEqualTo(1);
		assertThat(counts.pendingReview()).isEqualTo(1);
		assertThat(counts.approved()).isEqualTo(1);
		assertThat(counts.sent()).isEqualTo(1);

		assertThat(repository.findSubmissions(assignmentId, "all", Pageable.unpaged())).hasSize(4);
		assertThat(repository.findSubmissions(assignmentId, "ai_processing", Pageable.unpaged()))
				.extracting(TeacherSubmissionRepository.SubmissionRow::studentName)
				.containsExactly("Hồ Văn Tiết");
		assertThat(repository.findSubmissions(assignmentId, "pending_review", Pageable.unpaged()))
				.extracting(TeacherSubmissionRepository.SubmissionRow::studentName)
				.containsExactly("Nguyễn Minh Anh");
		assertThat(repository.findSubmissions(assignmentId, "approved", Pageable.unpaged()))
				.extracting(TeacherSubmissionRepository.SubmissionRow::studentName)
				.containsExactly("Trần Quốc Bảo");
		assertThat(repository.findSubmissions(assignmentId, "sent", Pageable.unpaged()))
				.extracting(TeacherSubmissionRepository.SubmissionRow::studentName)
				.containsExactly("Lê Thị Thu Hà");

		var events = repository.findProctorEventsByAttemptIds(List.of(attemptPendingId));
		assertThat(events).hasSize(2);
		assertThat(events.getFirst().eventType()).isEqualTo("tab_hidden");
		assertThat(events.getLast().eventType()).isEqualTo("tab_visible");
	}

	@Test
	void overviewCountsDistinctWarnedStudentsAndTabLeaves() {
		var rows = repository.findAssignmentsOverview(teacherId, classId);
		assertThat(rows).hasSize(1);
		var row = rows.getFirst();
		assertThat(row.submittedCount()).isEqualTo(4);
		assertThat(row.aiProcessingCount()).isEqualTo(1);
		assertThat(row.pendingReviewCount()).isEqualTo(1);
		assertThat(row.approvedCount()).isEqualTo(1);
		assertThat(row.sentCount()).isEqualTo(1);
		assertThat(row.proctorWarningCount()).isEqualTo(1);
		assertThat(row.tabLeaveCount()).isEqualTo(1);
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
			String mode, Integer durationSeconds) {
		entityManager.createNativeQuery("""
				INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, duration_seconds)
				VALUES (?, ?, ?, ?, ?)
				""")
				.setParameter(1, classroomId)
				.setParameter(2, examVersionId)
				.setParameter(3, assignedBy)
				.setParameter(4, mode)
				.setParameter(5, durationSeconds)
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
			BigDecimal aiDraftScore, BigDecimal teacherScore, BigDecimal score) {
		entityManager.createNativeQuery("""
				INSERT INTO attempt_results (attempt_id, grading_status, review_status, ai_draft_score, teacher_score, score)
				VALUES (?, ?, ?, ?, ?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, gradingStatus)
				.setParameter(3, reviewStatus)
				.setParameter(4, aiDraftScore)
				.setParameter(5, teacherScore)
				.setParameter(6, score)
				.executeUpdate();
	}

	private void insertProctorEvent(long attemptId, String eventType, Instant observedAt) {
		entityManager.createNativeQuery("""
				INSERT INTO proctor_events (attempt_id, event_type, observed_at)
				VALUES (?, ?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, eventType)
				.setParameter(3, observedAt)
				.executeUpdate();
	}

	private long lastInsertId(String tableName) {
		return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM " + tableName)
				.getSingleResult()).longValue();
	}
}
