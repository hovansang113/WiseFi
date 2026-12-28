package com.wisefi.api.submission.repository;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-student-submission-repo-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:student-submission-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class StudentSubmissionRepositoryTests {
	@Autowired
	private StudentSubmissionRepository repository;

	@PersistenceContext
	private EntityManager entityManager;

	private long studentId;
	private long assignmentId;

	@DynamicPropertySource
	static void configureJwtSecret(DynamicPropertyRegistry registry) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		registry.add("wisefi.jwt.secret", () -> Base64.getEncoder().encodeToString(key));
	}

	@BeforeEach
	void seedFixtures() {
		long teacherId = insertUser("teacher@wisefi.vn", "Đinh Thị Mừng", "teacher");
		studentId = insertUser("student@wisefi.vn", "Hồ Văn Tiết", "student");
		long classId = insertClassroom(teacherId, "ENG-10A · English 10A");
		insertMember(classId, studentId);
		long examId = insertExam(teacherId);
		long versionId = insertExamVersion(examId, "Unit 4 Exam");
		assignmentId = insertAssignment(classId, versionId, teacherId, "exam");
		long attemptId = insertAttempt(assignmentId, classId, studentId);
		insertResult(attemptId);

		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void findsSubmissionWithAttemptAndResultBreakdown() {
		var row = repository.findSubmissionForStudent(studentId, assignmentId).orElseThrow();
		assertThat(row.classroomRawName()).isEqualTo("ENG-10A · English 10A");
		assertThat(row.teacherName()).isEqualTo("Đinh Thị Mừng");
		assertThat(row.title()).isEqualTo("Unit 4 Exam");
		assertThat(row.attemptStatus()).isEqualTo("submitted");
		assertThat(row.gradingStatus()).isEqualTo("ready");
		assertThat(row.score()).isEqualByComparingTo(new BigDecimal("8.540"));
		assertThat(row.correctCount()).isEqualTo(8);
		assertThat(row.incorrectCount()).isEqualTo(2);
		assertThat(row.blankCount()).isEqualTo(0);
		assertThat(row.itemResultsJson()).contains("\"q1\"");
		assertThat(row.topicAnalysisJson()).contains("Grammar");
		assertThat(row.gradedAt()).isEqualTo(Instant.parse("2026-12-24T02:00:00Z"));
	}

	@Test
	void returnsEmptyWhenAssignmentIsNotForStudentOrClassIsArchived() {
		long otherStudentId = insertUser("other@wisefi.vn", "Nguyễn Minh Anh", "student");
		assertThat(repository.findSubmissionForStudent(otherStudentId, assignmentId)).isEmpty();

		entityManager.createQuery("update ClassroomEntity c set c.archivedAt = :archivedAt")
				.setParameter("archivedAt", Instant.parse("2026-12-25T00:00:00Z"))
				.executeUpdate();
		entityManager.clear();
		assertThat(repository.findSubmissionForStudent(studentId, assignmentId)).isEmpty();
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

	private long insertClassroom(long teacherId, String name) {
		entityManager.createNativeQuery("""
				INSERT INTO classrooms (teacher_id, name, join_code_hash)
				VALUES (?, ?, ?)
				""")
				.setParameter(1, teacherId)
				.setParameter(2, name)
				.setParameter(3, "code-" + teacherId)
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

	private long insertExamVersion(long examId, String title) {
		entityManager.createNativeQuery("""
				INSERT INTO exam_versions (exam_id, version_no, title)
				VALUES (?, ?, ?)
				""")
				.setParameter(1, examId)
				.setParameter(2, 1)
				.setParameter(3, title)
				.executeUpdate();
		return lastInsertId("exam_versions");
	}

	private long insertAssignment(long classroomId, long examVersionId, long assignedBy, String mode) {
		entityManager.createNativeQuery("""
				INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, duration_seconds)
				VALUES (?, ?, ?, ?, ?)
				""")
				.setParameter(1, classroomId)
				.setParameter(2, examVersionId)
				.setParameter(3, assignedBy)
				.setParameter(4, mode)
				.setParameter(5, 1800)
				.executeUpdate();
		return lastInsertId("assignments");
	}

	private long insertAttempt(long assignmentId, long classroomId, long studentId) {
		entityManager.createNativeQuery("""
				INSERT INTO attempts (assignment_id, classroom_id, student_id, status,
					started_at, deadline_at, submitted_at)
				VALUES (?, ?, ?, 'submitted', ?, ?, ?)
				""")
				.setParameter(1, assignmentId)
				.setParameter(2, classroomId)
				.setParameter(3, studentId)
				.setParameter(4, Instant.parse("2026-12-24T01:00:00Z"))
				.setParameter(5, Instant.parse("2026-12-24T02:00:00Z"))
				.setParameter(6, Instant.parse("2026-12-24T01:55:00Z"))
				.executeUpdate();
		return lastInsertId("attempts");
	}

	private void insertResult(long attemptId) {
		entityManager.createNativeQuery("""
				INSERT INTO attempt_results (attempt_id, grading_status, score, correct_count,
					incorrect_count, blank_count, item_results, topic_analysis, graded_at)
				VALUES (?, 'ready', ?, 8, 2, 0, ?, ?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, new BigDecimal("8.540"))
				.setParameter(3, "{\"q1\":{\"correct\":true}}")
				.setParameter(4, "[{\"topic\":\"Grammar\"}]")
				.setParameter(5, Instant.parse("2026-12-24T02:00:00Z"))
				.executeUpdate();
	}

	private long lastInsertId(String tableName) {
		return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM " + tableName)
				.getSingleResult()).longValue();
	}
}
