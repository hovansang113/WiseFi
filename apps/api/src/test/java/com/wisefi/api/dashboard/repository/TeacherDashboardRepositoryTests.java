package com.wisefi.api.dashboard.repository;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import com.wisefi.api.dashboard.repository.TeacherDashboardRepository.AssignmentMetricsRow;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository.ClassroomMetricsRow;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository.RecentAssignmentRow;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-dashboard-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:dashboard-test-schema.sql",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class TeacherDashboardRepositoryTests {
	@Autowired
	private TeacherDashboardRepository repository;

	@Autowired
	private TeacherDashboardService dashboardService;

	@PersistenceContext
	private EntityManager entityManager;

	private long teacherId;
	private long otherTeacherId;
	private long classAId;
	private long classEmptyId;
	private long assignmentExamId;
	private long assignmentPracticeId;

	@DynamicPropertySource
	static void configureJwtSecret(DynamicPropertyRegistry registry) {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		String encoded = Base64.getEncoder().encodeToString(key);
		registry.add("wisefi.jwt.secret", () -> encoded);
	}

	@BeforeEach
	void seedFixtures() {
		teacherId = insertUser("teacher@wisefi.vn", "Teacher One", "teacher");
		otherTeacherId = insertUser("other@wisefi.vn", "Teacher Two", "teacher");
		long student1Id = insertUser("s1@wisefi.vn", "Student One", "student");
		long student2Id = insertUser("s2@wisefi.vn", "Student Two", "student");
		long student3Id = insertUser("s3@wisefi.vn", "Student Three", "student");

		classAId = insertClassroom(teacherId, "ENG-10A · English 10A", "join-a",
				Instant.parse("2026-12-10T08:00:00Z"));
		classEmptyId = insertClassroom(teacherId, "ENG-10B · English 10B", "join-b",
				Instant.parse("2026-12-11T08:00:00Z"));
		insertClassroom(otherTeacherId, "OTHER-1 · Other Class", "join-o",
				Instant.parse("2026-12-12T08:00:00Z"));

		insertMember(classAId, student1Id);
		insertMember(classAId, student2Id);
		insertMember(classAId, student3Id);

		long examId = insertExam(teacherId);
		long v1 = insertExamVersion(examId, 1, "Unit 4 Exam");
		long v2 = insertExamVersion(examId, 2, "Practice Present Simple");

		assignmentExamId = insertAssignment(classAId, v1, teacherId, "exam", 1800,
				Instant.parse("2026-12-19T08:00:00Z"));
		assignmentPracticeId = insertAssignment(classAId, v2, teacherId, "practice", null,
				Instant.parse("2026-12-20T08:00:00Z"));

		// Student 1: submitted exam, ready score 8.5, 2 tab_hidden events
		long a1 = insertAttempt(assignmentExamId, classAId, student1Id, "submitted");
		insertAttemptResult(a1, "ready", new BigDecimal("8.500"));
		insertProctorEvent(a1, "tab_hidden");
		insertProctorEvent(a1, "tab_hidden");

		// Student 2: submitted exam, queued (pending review)
		long a2 = insertAttempt(assignmentExamId, classAId, student2Id, "submitted");
		insertAttemptResult(a2, "queued", null);
		insertProctorEvent(a2, "share_stopped");

		// Student 3: in_progress exam (counts toward activeExamCount)
		insertAttempt(assignmentExamId, classAId, student3Id, "in_progress");

		// Student 1: submitted practice, NO attempt_results row yet (left join -> pending review)
		insertAttempt(assignmentPracticeId, classAId, student1Id, "submitted");

		// Student 2: timed_out practice, processing (pending review)
		long p2 = insertAttempt(assignmentPracticeId, classAId, student2Id, "timed_out");
		insertAttemptResult(p2, "processing", null);

		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void findClassroomsByTeacherIdAggregatesCountsAveragesAndOrder() {
		List<ClassroomMetricsRow> rows = repository.findClassroomsByTeacherId(teacherId);

		assertThat(rows).hasSize(2);
		// Ordered by createdAt desc -> classEmptyId comes first (null avg score, 0 counts)
		ClassroomMetricsRow emptyClass = rows.get(0);
		assertThat(emptyClass.id()).isEqualTo(classEmptyId);
		assertThat(emptyClass.studentCount()).isZero();
		assertThat(emptyClass.pendingReviewCount()).isZero();
		assertThat(emptyClass.activeExamCount()).isZero();
		assertThat(emptyClass.averageScore()).isNull();
		assertThat(emptyClass.gradedAssignmentCount()).isZero();
		assertThat(emptyClass.archivedAt()).isNull();

		ClassroomMetricsRow classA = rows.get(1);
		assertThat(classA.id()).isEqualTo(classAId);
		assertThat(classA.studentCount()).isEqualTo(3);
		// Pending review: a2 (queued) + p1 (no result row) + p2 (processing) = 3
		assertThat(classA.pendingReviewCount()).isEqualTo(3);
		assertThat(classA.activeExamCount()).isEqualTo(1);
		assertThat(classA.averageScore()).isEqualTo(8.5);
		assertThat(classA.gradedAssignmentCount()).isEqualTo(1);
	}

	@Test
	void findClassroomByIdAndTeacherIdEnforcesOwnership() {
		assertThat(repository.findClassroomByIdAndTeacherId(classAId, teacherId)).isPresent();
		assertThat(repository.findClassroomByIdAndTeacherId(classAId, otherTeacherId)).isEmpty();
	}

	@Test
	void findRecentAssignmentsByTeacherIdHonorsOrderAndPageable() {
		List<RecentAssignmentRow> topOne = repository.findRecentAssignmentsByTeacherId(
				teacherId, PageRequest.of(0, 1));

		assertThat(topOne).hasSize(1);
		RecentAssignmentRow latest = topOne.getFirst();
		assertThat(latest.id()).isEqualTo(assignmentPracticeId);
		assertThat(latest.title()).isEqualTo("Practice Present Simple");
		assertThat(latest.studentCount()).isEqualTo(3);
		assertThat(latest.submittedCount()).isEqualTo(2);
		assertThat(latest.pendingReviewCount()).isEqualTo(2);
		assertThat(latest.inProgressCount()).isZero();
		assertThat(latest.readyCount()).isZero();
		assertThat(repository.findRecentAssignmentsByTeacherId(teacherId, PageRequest.of(0, 2)).getLast().readyCount())
				.isEqualTo(1);
	}

	@Test
	void archivedClassIsVisibleButExcludedFromActiveStatsAndRecentAssignments() {
		entityManager.createQuery("update ClassroomEntity c set c.archivedAt = :archivedAt where c.id = :classId")
				.setParameter("archivedAt", Instant.parse("2026-12-21T08:00:00Z"))
				.setParameter("classId", classAId)
				.executeUpdate();

		var dashboard = dashboardService.getDashboard(teacherId).orElseThrow();
		assertThat(dashboard.classes()).hasSize(2).anySatisfy(classroom -> {
			assertThat(classroom.id()).isEqualTo(classAId);
			assertThat(classroom.displayCode()).isEqualTo("ENG-10A");
			assertThat(classroom.archived()).isTrue();
		});
		assertThat(dashboard.stats().activeClassCount()).isEqualTo(1);
		assertThat(dashboard.stats().pendingReviewCount()).isZero();
		assertThat(dashboard.stats().gradedAssignmentCount()).isZero();
		assertThat(dashboard.recentAssignments()).isEmpty();
		assertThat(dashboardService.getClassDetail(teacherId, classAId).orElseThrow().classroom().archived()).isTrue();
	}

	@Test
	void findAssignmentsByClassroomIdComputesProctorAndResultMetrics() {
		List<AssignmentMetricsRow> rows = repository.findAssignmentsByClassroomId(classAId);

		assertThat(rows).hasSize(2);
		AssignmentMetricsRow examRow = rows.get(1);
		assertThat(examRow.id()).isEqualTo(assignmentExamId);
		assertThat(examRow.durationSeconds()).isEqualTo(1800);
		assertThat(examRow.submittedCount()).isEqualTo(2);
		assertThat(examRow.pendingReviewCount()).isEqualTo(1);
		assertThat(examRow.readyCount()).isEqualTo(1);
		// Student 1 (2 tab_hidden) + Student 2 (1 share_stopped) = 2 distinct students
		assertThat(examRow.proctorWarningCount()).isEqualTo(2);
		assertThat(examRow.tabLeaveCount()).isEqualTo(2);
		assertThat(examRow.inProgressCount()).isEqualTo(1);
		assertThat(examRow.averageScore()).isEqualTo(8.5);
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

	private long insertClassroom(long teacherId, String name, String joinCodeHash, Instant createdAt) {
		entityManager.createNativeQuery("""
				INSERT INTO classrooms (teacher_id, name, join_code_hash, created_at)
				VALUES (?, ?, ?, ?)
				""")
				.setParameter(1, teacherId)
				.setParameter(2, name)
				.setParameter(3, joinCodeHash)
				.setParameter(4, createdAt)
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
			String mode, Integer durationSeconds, Instant assignedAt) {
		entityManager.createNativeQuery("""
				INSERT INTO assignments (classroom_id, exam_version_id, assigned_by, mode, duration_seconds, assigned_at)
				VALUES (?, ?, ?, ?, ?, ?)
				""")
				.setParameter(1, classroomId)
				.setParameter(2, examVersionId)
				.setParameter(3, assignedBy)
				.setParameter(4, mode)
				.setParameter(5, durationSeconds)
				.setParameter(6, assignedAt)
				.executeUpdate();
		return lastInsertId("assignments");
	}

	private long insertAttempt(long assignmentId, long classroomId, long studentId, String status) {
		entityManager.createNativeQuery("""
				INSERT INTO attempts (assignment_id, classroom_id, student_id, status)
				VALUES (?, ?, ?, ?)
				""")
				.setParameter(1, assignmentId)
				.setParameter(2, classroomId)
				.setParameter(3, studentId)
				.setParameter(4, status)
				.executeUpdate();
		return lastInsertId("attempts");
	}

	private void insertAttemptResult(long attemptId, String gradingStatus, BigDecimal score) {
		entityManager.createNativeQuery("""
				INSERT INTO attempt_results (attempt_id, grading_status, score)
				VALUES (?, ?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, gradingStatus)
				.setParameter(3, score)
				.executeUpdate();
	}

	private void insertProctorEvent(long attemptId, String eventType) {
		entityManager.createNativeQuery("""
				INSERT INTO proctor_events (attempt_id, event_type)
				VALUES (?, ?)
				""")
				.setParameter(1, attemptId)
				.setParameter(2, eventType)
				.executeUpdate();
	}

	private long lastInsertId(String tableName) {
		Number id = (Number) entityManager.createNativeQuery("SELECT MAX(id) FROM " + tableName)
				.getSingleResult();
		return id.longValue();
	}
}
