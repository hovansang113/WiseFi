package com.wisefi.api.submission.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TeacherSubmissionRepository {
	private final JdbcTemplate jdbc;

	public TeacherSubmissionRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<ClassroomRow> findClassroomForTeacher(long teacherId, long classId) {
		List<ClassroomRow> rows = jdbc.query("""
				SELECT c.id,
				       c.name,
				       (SELECT COUNT(*) FROM classroom_members cm WHERE cm.classroom_id = c.id) AS student_count
				FROM classrooms c
				WHERE c.id = ?
				  AND c.teacher_id = ?
				""",
				(rs, rowNum) -> new ClassroomRow(
						rs.getLong("id"),
						rs.getString("name"),
						rs.getInt("student_count")),
				classId,
				teacherId);
		return rows.stream().findFirst();
	}

	public List<AssignmentOverviewRow> findAssignmentsOverview(long teacherId, long classId) {
		return jdbc.query("""
				SELECT a.id,
				       v.title,
				       a.mode,
				       a.duration_seconds,
				       a.assigned_at,
				       (SELECT COUNT(*)
				        FROM attempts t
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')) AS submitted_count,
				       (SELECT COUNT(*)
				        FROM attempts t
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('awaiting_permission', 'in_progress')) AS in_progress_count,
				       (SELECT COUNT(*)
				        FROM attempts t
				        LEFT JOIN attempt_results r ON r.attempt_id = t.id
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')
				          AND COALESCE(r.review_status, 'ai_processing') = 'ai_processing') AS ai_processing_count,
				       (SELECT COUNT(*)
				        FROM attempts t
				        JOIN attempt_results r ON r.attempt_id = t.id
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')
				          AND r.review_status = 'pending_review') AS pending_review_count,
				       (SELECT COUNT(*)
				        FROM attempts t
				        JOIN attempt_results r ON r.attempt_id = t.id
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')
				          AND r.review_status = 'approved') AS approved_count,
				       (SELECT COUNT(*)
				        FROM attempts t
				        JOIN attempt_results r ON r.attempt_id = t.id
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')
				          AND r.review_status = 'sent') AS sent_count,
				       (SELECT COUNT(DISTINCT t.student_id)
				        FROM attempts t
				        JOIN proctor_events pe ON pe.attempt_id = t.id
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')
				          AND pe.event_type IN ('tab_hidden', 'share_stopped', 'share_interrupted')) AS proctor_warning_count,
				       (SELECT COUNT(*)
				        FROM attempts t
				        JOIN proctor_events pe ON pe.attempt_id = t.id
				        WHERE t.assignment_id = a.id
				          AND t.status IN ('submitted', 'timed_out')
				          AND pe.event_type = 'tab_hidden') AS tab_leave_count
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN exam_versions v ON v.id = a.exam_version_id
				WHERE a.classroom_id = ?
				  AND c.teacher_id = ?
				ORDER BY a.assigned_at DESC, a.id DESC
				""",
				TeacherSubmissionRepository::mapAssignmentOverviewRow,
				classId,
				teacherId);
	}

	public Optional<AssignmentHeaderRow> findAssignmentForTeacher(long teacherId, long classId, long assignmentId) {
		List<AssignmentHeaderRow> rows = jdbc.query("""
				SELECT a.id,
				       v.title,
				       a.mode,
				       a.duration_seconds,
				       a.assigned_at
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN exam_versions v ON v.id = a.exam_version_id
				WHERE a.id = ?
				  AND a.classroom_id = ?
				  AND c.teacher_id = ?
				""",
				(rs, rowNum) -> {
					Number duration = (Number) rs.getObject("duration_seconds");
					return new AssignmentHeaderRow(
							rs.getLong("id"),
							rs.getString("title"),
							rs.getString("mode"),
							duration == null ? null : duration.intValue(),
							toInstant(rs.getTimestamp("assigned_at")));
				},
				assignmentId,
				classId,
				teacherId);
		return rows.stream().findFirst();
	}

	public StatusCountsRow countSubmissionsByStatus(long assignmentId) {
		return jdbc.queryForObject("""
				SELECT COUNT(*) AS total_count,
				       COALESCE(SUM(CASE WHEN COALESCE(r.review_status, 'ai_processing') = 'ai_processing' THEN 1 ELSE 0 END), 0) AS ai_processing_count,
				       COALESCE(SUM(CASE WHEN r.review_status = 'pending_review' THEN 1 ELSE 0 END), 0) AS pending_review_count,
				       COALESCE(SUM(CASE WHEN r.review_status = 'approved' THEN 1 ELSE 0 END), 0) AS approved_count,
				       COALESCE(SUM(CASE WHEN r.review_status = 'sent' THEN 1 ELSE 0 END), 0) AS sent_count
				FROM attempts t
				LEFT JOIN attempt_results r ON r.attempt_id = t.id
				WHERE t.assignment_id = ?
				  AND t.status IN ('submitted', 'timed_out')
				""",
				(rs, rowNum) -> new StatusCountsRow(
						rs.getInt("total_count"),
						rs.getInt("ai_processing_count"),
						rs.getInt("pending_review_count"),
						rs.getInt("approved_count"),
						rs.getInt("sent_count")),
				assignmentId);
	}

	public List<SubmissionRow> findSubmissions(long assignmentId, String statusFilter, Integer limit) {
		StringBuilder sql = new StringBuilder("""
				SELECT t.id AS attempt_id,
				       t.student_id,
				       u.full_name AS student_name,
				       t.status AS attempt_status,
				       t.submitted_at,
				       t.deadline_at,
				       COALESCE(r.review_status, 'ai_processing') AS review_status,
				       r.ai_draft_score,
				       r.teacher_score,
				       r.score
				FROM attempts t
				JOIN users u ON u.id = t.student_id
				LEFT JOIN attempt_results r ON r.attempt_id = t.id
				WHERE t.assignment_id = ?
				  AND t.status IN ('submitted', 'timed_out')
				""");

		List<Object> params = new ArrayList<>();
		params.add(assignmentId);
		if (statusFilter != null && !"all".equals(statusFilter)) {
			sql.append(" AND COALESCE(r.review_status, 'ai_processing') = ? ");
			params.add(statusFilter);
		}
		sql.append(" ORDER BY t.submitted_at DESC, t.id DESC ");
		if (limit != null) {
			sql.append(" LIMIT ? ");
			params.add(limit);
		}
		return jdbc.query(sql.toString(), TeacherSubmissionRepository::mapSubmissionRow, params.toArray());
	}

	public List<ProctorEventRow> findProctorEventsByAttemptIds(List<Long> attemptIds) {
		if (attemptIds.isEmpty()) {
			return List.of();
		}
		String placeholders = String.join(",", Collections.nCopies(attemptIds.size(), "?"));
		String sql = """
				SELECT id,
				       attempt_id,
				       event_type,
				       observed_at,
				       received_at
				FROM proctor_events
				WHERE attempt_id IN (%s)
				ORDER BY attempt_id ASC, COALESCE(observed_at, received_at) ASC, id ASC
				""".formatted(placeholders);
		return jdbc.query(sql, TeacherSubmissionRepository::mapProctorEventRow, attemptIds.toArray());
	}

	private static AssignmentOverviewRow mapAssignmentOverviewRow(ResultSet rs, int rowNum) throws SQLException {
		Number duration = (Number) rs.getObject("duration_seconds");
		return new AssignmentOverviewRow(
				rs.getLong("id"),
				rs.getString("title"),
				rs.getString("mode"),
				duration == null ? null : duration.intValue(),
				toInstant(rs.getTimestamp("assigned_at")),
				rs.getInt("submitted_count"),
				rs.getInt("in_progress_count"),
				rs.getInt("ai_processing_count"),
				rs.getInt("pending_review_count"),
				rs.getInt("approved_count"),
				rs.getInt("sent_count"),
				rs.getInt("proctor_warning_count"),
				rs.getInt("tab_leave_count"));
	}

	private static SubmissionRow mapSubmissionRow(ResultSet rs, int rowNum) throws SQLException {
		return new SubmissionRow(
				rs.getLong("attempt_id"),
				rs.getLong("student_id"),
				rs.getString("student_name"),
				rs.getString("attempt_status"),
				toInstant(rs.getTimestamp("submitted_at")),
				toInstant(rs.getTimestamp("deadline_at")),
				rs.getString("review_status"),
				rs.getBigDecimal("ai_draft_score"),
				rs.getBigDecimal("teacher_score"),
				rs.getBigDecimal("score"));
	}

	private static ProctorEventRow mapProctorEventRow(ResultSet rs, int rowNum) throws SQLException {
		return new ProctorEventRow(
				rs.getLong("id"),
				rs.getLong("attempt_id"),
				rs.getString("event_type"),
				toInstant(rs.getTimestamp("observed_at")),
				toInstant(rs.getTimestamp("received_at")));
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	public record ClassroomRow(long id, String rawName, int studentCount) {
	}

	public record AssignmentHeaderRow(long id, String title, String mode, Integer durationSeconds, Instant assignedAt) {
	}

	public record AssignmentOverviewRow(
			long id,
			String title,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			int submittedCount,
			int inProgressCount,
			int aiProcessingCount,
			int pendingReviewCount,
			int approvedCount,
			int sentCount,
			int proctorWarningCount,
			int tabLeaveCount
	) {
	}

	public record StatusCountsRow(int all, int aiProcessing, int pendingReview, int approved, int sent) {
	}

	public record SubmissionRow(
			long attemptId,
			long studentId,
			String studentName,
			String attemptStatus,
			Instant submittedAt,
			Instant deadlineAt,
			String reviewStatus,
			BigDecimal aiDraftScore,
			BigDecimal teacherScore,
			BigDecimal fallbackScore
	) {
	}

	public record ProctorEventRow(
			long id,
			long attemptId,
			String eventType,
			Instant observedAt,
			Instant receivedAt
	) {
	}
}
