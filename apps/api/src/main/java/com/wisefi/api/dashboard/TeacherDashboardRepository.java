package com.wisefi.api.dashboard;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TeacherDashboardRepository {
	private final JdbcTemplate jdbcTemplate;

	public TeacherDashboardRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	record ClassroomMetricsRow(
			long id,
			String rawName,
			int studentCount,
			int pendingReviewCount,
			int activeExamCount,
			BigDecimal averageScore,
			int publishedCount
	) {
	}

	record RecentAssignmentRow(
			long id,
			long classroomId,
			String classroomRawName,
			String title,
			String mode,
			Instant assignedAt,
			int studentCount,
			int submittedCount,
			int pendingReviewCount,
			int inProgressCount
	) {
	}

	record AssignmentMetricsRow(
			long id,
			long classroomId,
			String title,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			int submittedCount,
			int pendingReviewCount,
			int readyCount,
			int proctorWarningCount,
			int tabLeaveCount,
			int inProgressCount,
			BigDecimal averageScore
	) {
	}

	List<ClassroomMetricsRow> findClassroomsByTeacherId(long teacherId) {
		return jdbcTemplate.query(
				"""
				SELECT
				    c.id,
				    c.name,
				    (SELECT COUNT(*) FROM classroom_members cm WHERE cm.classroom_id = c.id) AS student_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     LEFT JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.classroom_id = c.id
				       AND t.status IN ('submitted', 'timed_out')
				       AND (r.attempt_id IS NULL OR r.grading_status IN ('queued', 'processing'))) AS pending_review_count,
				    (SELECT COUNT(DISTINCT a.id)
				     FROM assignments a
				     JOIN attempts t ON t.assignment_id = a.id
				     WHERE a.classroom_id = c.id
				       AND a.mode = 'exam'
				       AND t.status IN ('awaiting_permission', 'in_progress')) AS active_exam_count,
				    (SELECT AVG(r.score)
				     FROM attempts t
				     JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.classroom_id = c.id
				       AND r.grading_status = 'ready') AS avg_score,
				    (SELECT COUNT(DISTINCT a.id)
				     FROM assignments a
				     JOIN attempts t ON t.assignment_id = a.id
				     JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE a.classroom_id = c.id
				       AND r.grading_status = 'ready') AS published_count
				FROM classrooms c
				WHERE c.teacher_id = ?
				ORDER BY c.created_at DESC, c.id DESC
				""",
				(rs, rowNum) -> new ClassroomMetricsRow(
						rs.getLong("id"),
						rs.getString("name"),
						rs.getInt("student_count"),
						rs.getInt("pending_review_count"),
						rs.getInt("active_exam_count"),
						rs.getBigDecimal("avg_score"),
						rs.getInt("published_count")
				),
				teacherId
		);
	}

	Optional<ClassroomMetricsRow> findClassroomByIdAndTeacherId(long classId, long teacherId) {
		List<ClassroomMetricsRow> rows = jdbcTemplate.query(
				"""
				SELECT
				    c.id,
				    c.name,
				    (SELECT COUNT(*) FROM classroom_members cm WHERE cm.classroom_id = c.id) AS student_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     LEFT JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.classroom_id = c.id
				       AND t.status IN ('submitted', 'timed_out')
				       AND (r.attempt_id IS NULL OR r.grading_status IN ('queued', 'processing'))) AS pending_review_count,
				    (SELECT COUNT(DISTINCT a.id)
				     FROM assignments a
				     JOIN attempts t ON t.assignment_id = a.id
				     WHERE a.classroom_id = c.id
				       AND a.mode = 'exam'
				       AND t.status IN ('awaiting_permission', 'in_progress')) AS active_exam_count,
				    (SELECT AVG(r.score)
				     FROM attempts t
				     JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.classroom_id = c.id
				       AND r.grading_status = 'ready') AS avg_score,
				    (SELECT COUNT(DISTINCT a.id)
				     FROM assignments a
				     JOIN attempts t ON t.assignment_id = a.id
				     JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE a.classroom_id = c.id
				       AND r.grading_status = 'ready') AS published_count
				FROM classrooms c
				WHERE c.id = ? AND c.teacher_id = ?
				LIMIT 1
				""",
				(rs, rowNum) -> new ClassroomMetricsRow(
						rs.getLong("id"),
						rs.getString("name"),
						rs.getInt("student_count"),
						rs.getInt("pending_review_count"),
						rs.getInt("active_exam_count"),
						rs.getBigDecimal("avg_score"),
						rs.getInt("published_count")
				),
				classId,
				teacherId
		);
		return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
	}

	List<RecentAssignmentRow> findRecentAssignmentsByTeacherId(long teacherId, int limit) {
		return jdbcTemplate.query(
				"""
				SELECT
				    a.id,
				    a.classroom_id,
				    c.name AS classroom_name,
				    ev.title,
				    a.mode,
				    a.assigned_at,
				    (SELECT COUNT(*) FROM classroom_members cm WHERE cm.classroom_id = c.id) AS student_count,
				    (SELECT COUNT(*) FROM attempts t WHERE t.assignment_id = a.id AND t.status IN ('submitted', 'timed_out')) AS submitted_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     LEFT JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.assignment_id = a.id
				       AND t.status IN ('submitted', 'timed_out')
				       AND (r.attempt_id IS NULL OR r.grading_status IN ('queued', 'processing'))) AS pending_review_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     WHERE t.assignment_id = a.id
				       AND t.status IN ('awaiting_permission', 'in_progress')) AS in_progress_count
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN exam_versions ev ON ev.id = a.exam_version_id
				WHERE c.teacher_id = ?
				ORDER BY a.assigned_at DESC, a.id DESC
				LIMIT ?
				""",
				(rs, rowNum) -> {
					Timestamp assignedAt = rs.getTimestamp("assigned_at");
					return new RecentAssignmentRow(
							rs.getLong("id"),
							rs.getLong("classroom_id"),
							rs.getString("classroom_name"),
							rs.getString("title"),
							rs.getString("mode"),
							assignedAt == null ? Instant.now() : assignedAt.toInstant(),
							rs.getInt("student_count"),
							rs.getInt("submitted_count"),
							rs.getInt("pending_review_count"),
							rs.getInt("in_progress_count")
					);
				},
				teacherId,
				limit
		);
	}

	List<AssignmentMetricsRow> findAssignmentsByClassroomId(long classId) {
		return jdbcTemplate.query(
				"""
				SELECT
				    a.id,
				    a.classroom_id,
				    ev.title,
				    a.mode,
				    a.duration_seconds,
				    a.assigned_at,
				    (SELECT COUNT(*) FROM attempts t WHERE t.assignment_id = a.id AND t.status IN ('submitted', 'timed_out')) AS submitted_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     LEFT JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.assignment_id = a.id
				       AND t.status IN ('submitted', 'timed_out')
				       AND (r.attempt_id IS NULL OR r.grading_status IN ('queued', 'processing'))) AS pending_review_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.assignment_id = a.id
				       AND r.grading_status = 'ready') AS ready_count,
				    (SELECT COUNT(DISTINCT t.student_id)
				     FROM attempts t
				     JOIN proctor_events pe ON pe.attempt_id = t.id
				     WHERE t.assignment_id = a.id
				       AND pe.event_type IN ('tab_hidden', 'share_stopped', 'share_interrupted')) AS proctor_warning_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     JOIN proctor_events pe ON pe.attempt_id = t.id
				     WHERE t.assignment_id = a.id
				       AND pe.event_type = 'tab_hidden') AS tab_leave_count,
				    (SELECT COUNT(*)
				     FROM attempts t
				     WHERE t.assignment_id = a.id
				       AND t.status IN ('awaiting_permission', 'in_progress')) AS in_progress_count,
				    (SELECT AVG(r.score)
				     FROM attempts t
				     JOIN attempt_results r ON r.attempt_id = t.id
				     WHERE t.assignment_id = a.id
				       AND r.grading_status = 'ready') AS avg_score
				FROM assignments a
				JOIN exam_versions ev ON ev.id = a.exam_version_id
				WHERE a.classroom_id = ?
				ORDER BY a.assigned_at DESC, a.id DESC
				""",
				(rs, rowNum) -> {
					Timestamp assignedAt = rs.getTimestamp("assigned_at");
					return new AssignmentMetricsRow(
							rs.getLong("id"),
							rs.getLong("classroom_id"),
							rs.getString("title"),
							rs.getString("mode"),
							rs.getObject("duration_seconds", Integer.class),
							assignedAt == null ? Instant.now() : assignedAt.toInstant(),
							rs.getInt("submitted_count"),
							rs.getInt("pending_review_count"),
							rs.getInt("ready_count"),
							rs.getInt("proctor_warning_count"),
							rs.getInt("tab_leave_count"),
							rs.getInt("in_progress_count"),
							rs.getBigDecimal("avg_score")
					);
				},
				classId
		);
	}
}
