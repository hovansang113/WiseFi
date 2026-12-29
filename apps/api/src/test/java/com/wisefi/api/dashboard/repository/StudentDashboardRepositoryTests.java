package com.wisefi.api.dashboard.repository;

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
		"spring.datasource.url=jdbc:h2:mem:wisefi-student-dashboard-repo-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:dashboard-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class StudentDashboardRepositoryTests {
	@Autowired
	private StudentDashboardRepository repository;

	@PersistenceContext
	private EntityManager entityManager;

	private long studentId;
	private long classroomId;
	private long approvedAssignmentId;
	private long unapprovedAssignmentId;
	private long inactiveAssignmentId;

	@DynamicPropertySource
	static void configureJwtSecret(DynamicPropertyRegistry registry) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		registry.add("wisefi.jwt.secret", () -> Base64.getEncoder().encodeToString(key));
	}

	@BeforeEach
	void seedAssignments() {
		long teacherId = insertUser("teacher@student-dashboard.test", "Teacher", "teacher");
		studentId = insertUser("student@student-dashboard.test", "Student", "student");
		classroomId = insertClassroom(teacherId);
		entityManager.createNativeQuery("INSERT INTO classroom_members (classroom_id, student_id) VALUES (?, ?)")
				.setParameter(1, classroomId).setParameter(2, studentId).executeUpdate();

		long approvedVersionId = insertVersion(teacherId, true);
		long unapprovedVersionId = insertVersion(teacherId, false);
		approvedAssignmentId = insertAssignment(teacherId, approvedVersionId, true);
		unapprovedAssignmentId = insertAssignment(teacherId, unapprovedVersionId, true);
		inactiveAssignmentId = insertAssignment(teacherId, approvedVersionId, false);
		insertStartedAttempt(inactiveAssignmentId);
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void listsOnlyActiveAssignmentsForApprovedVersions() {
		assertThat(repository.findAllAssignmentsForStudent(studentId))
				.extracting(StudentDashboardRepository.StudentAssignmentRow::getId)
				.containsExactly(approvedAssignmentId)
				.doesNotContain(unapprovedAssignmentId, inactiveAssignmentId);
	}

	@Test
	void classDetailUsesSameApprovalAndAssignmentVisibilityRules() {
		assertThat(repository.findAssignmentsForStudentInClass(studentId, classroomId))
				.extracting(StudentDashboardRepository.StudentAssignmentRow::getId)
				.containsExactly(approvedAssignmentId)
				.doesNotContain(unapprovedAssignmentId, inactiveAssignmentId);
	}

	private long insertUser(String email, String name, String role) {
		entityManager.createNativeQuery("INSERT INTO users (email, full_name, password_hash, role) VALUES (?, ?, 'hash', ?)")
				.setParameter(1, email).setParameter(2, name).setParameter(3, role).executeUpdate();
		return lastId("users");
	}

	private long insertClassroom(long teacherId) {
		entityManager.createNativeQuery("INSERT INTO classrooms (teacher_id, name, join_code_hash) VALUES (?, 'ENG-10A', ?)")
				.setParameter(1, teacherId).setParameter(2, "join-" + teacherId).executeUpdate();
		return lastId("classrooms");
	}

	private long insertVersion(long teacherId, boolean approved) {
		entityManager.createNativeQuery("INSERT INTO exams (owner_teacher_id) VALUES (?)")
				.setParameter(1, teacherId).executeUpdate();
		long examId = lastId("exams");
		entityManager.createNativeQuery("""
				INSERT INTO exam_versions (exam_id, version_no, title, approved_by, approved_at)
				VALUES (?, 1, 'Task', ?, ?)
				""")
				.setParameter(1, examId)
				.setParameter(2, approved ? teacherId : null)
				.setParameter(3, approved ? Instant.parse("2026-12-01T00:00:00Z") : null)
				.executeUpdate();
		return lastId("exam_versions");
	}

	private long insertAssignment(long teacherId, long versionId, boolean active) {
		entityManager.createNativeQuery("""
				INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, is_active)
				VALUES (?, ?, ?, 'exam', ?)
				""")
				.setParameter(1, classroomId).setParameter(2, versionId)
				.setParameter(3, teacherId).setParameter(4, active).executeUpdate();
		return lastId("assignments");
	}

	private void insertStartedAttempt(long assignmentId) {
		entityManager.createNativeQuery("""
				INSERT INTO attempts (assignment_id, classroom_id, student_id, status, started_at)
				VALUES (?, ?, ?, 'in_progress', ?)
				""")
				.setParameter(1, assignmentId).setParameter(2, classroomId).setParameter(3, studentId)
				.setParameter(4, Instant.parse("2026-12-10T00:00:00Z")).executeUpdate();
	}

	private long lastId(String table) {
		return ((Number) entityManager.createNativeQuery("SELECT MAX(id) FROM " + table).getSingleResult()).longValue();
	}
}
