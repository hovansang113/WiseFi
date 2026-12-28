package com.wisefi.api.pre_exam.repository;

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
		"spring.datasource.url=jdbc:h2:mem:wisefi-student-pre-exam-repo-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:student-submission-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class StudentPreExamRepositoryTests {
	@Autowired
	private StudentPreExamRepository repository;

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
		long versionId = insertExamVersion(examId, "Unit 4 Exam",
				"[{\"id\":\"q1\",\"type\":\"ESSAY\",\"prompt\":\"Write 120-150 words.\"}]",
				"{\"sections\":[{\"code\":\"WRITING\",\"wordCount\":130}]}");
		assignmentId = insertAssignment(classId, versionId, teacherId, "exam");
		long attemptId = insertAttempt(assignmentId, classId, studentId);

		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void findsAssignmentContextWithoutAttemptResult() {
		var row = repository.findAssignmentForStudent(studentId, assignmentId).orElseThrow();
		assertThat(row.classroomRawName()).isEqualTo("ENG-10A · English 10A");
		assertThat(row.teacherName()).isEqualTo("Đinh Thị Mừng");
		assertThat(row.title()).isEqualTo("Unit 4 Exam");
		assertThat(row.mode()).isEqualTo("exam");
		assertThat(row.durationSeconds()).isEqualTo(1800);
		assertThat(row.questionsJson()).contains("ESSAY");
		assertThat(row.examLayoutJson()).contains("WRITING");
		assertThat(row.scheduledStartAt()).isNull();
		assertThat(row.dueAt()).isEqualTo(Instant.parse("2026-12-26T14:00:00Z"));
		assertThat(row.monitorTab()).isTrue();
		assertThat(row.recordingRequired()).isTrue();
		assertThat(row.attemptStatus()).isEqualTo("in_progress");
		assertThat(row.gradingStatus()).isNull();
	}

	@Test
	void returnsEmptyWhenStudentIsNotEnrolled() {
		long otherStudentId = insertUser("other@wisefi.vn", "Nguyễn Minh Anh", "student");
		assertThat(repository.findAssignmentForStudent(otherStudentId, assignmentId)).isEmpty();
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

	private long insertExamVersion(long examId, String title, String questions, String layout) {
		entityManager.createNativeQuery("""
				INSERT INTO exam_versions (exam_id, version_no, title, questions, exam_layout)
				VALUES (?, ?, ?, ?, ?)
				""")
				.setParameter(1, examId)
				.setParameter(2, 1)
				.setParameter(3, title)
				.setParameter(4, questions)
				.setParameter(5, layout)
				.executeUpdate();
		return lastInsertId("exam_versions");
	}

	private long insertAssignment(long classroomId, long examVersionId, long assignedBy, String mode) {
		entityManager.createNativeQuery("""
				INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode,
					duration_seconds, monitor_tab, recording_required, due_at)
				VALUES (?, ?, ?, ?, ?, TRUE, TRUE, ?)
				""")
				.setParameter(1, classroomId)
				.setParameter(2, examVersionId)
				.setParameter(3, assignedBy)
				.setParameter(4, mode)
				.setParameter(5, 1800)
				.setParameter(6, Instant.parse("2026-12-26T14:00:00Z"))
				.executeUpdate();
		return lastInsertId("assignments");
	}

	private long insertAttempt(long assignmentId, long classroomId, long studentId) {
		entityManager.createNativeQuery("""
				INSERT INTO attempts (assignment_id, classroom_id, student_id, status, started_at)
				VALUES (?, ?, ?, 'in_progress', ?)
				""")
				.setParameter(1, assignmentId)
				.setParameter(2, classroomId)
				.setParameter(3, studentId)
				.setParameter(4, Instant.parse("2026-12-24T03:00:00Z"))
				.executeUpdate();
		return lastInsertId("attempts");
	}

	private long lastInsertId(String tableName) {
		return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM " + tableName)
				.getSingleResult()).longValue();
	}
}
