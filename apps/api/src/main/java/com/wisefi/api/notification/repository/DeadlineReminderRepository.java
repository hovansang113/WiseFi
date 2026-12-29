package com.wisefi.api.notification.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DeadlineReminderRepository {
	private final JdbcTemplate jdbc;

	public DeadlineReminderRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<DeadlineReminderCandidateRow> findUnsubmittedDueWithinWindow(
			Instant windowStartExclusive,
			Instant windowEndInclusive) {
		return jdbc.query("""
				SELECT m.student_id AS student_id,
				       a.id AS assignment_id,
				       a.classroom_id AS classroom_id,
				       c.name AS classroom_raw_name,
				       t.full_name AS teacher_name,
				       v.title AS assignment_title,
				       a.due_at AS due_at,
				       att.id AS attempt_id,
				       att.status AS attempt_status
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN classroom_members m ON m.classroom_id = c.id
				JOIN users u ON u.id = m.student_id
				JOIN users t ON t.id = c.teacher_id
				JOIN exam_versions v ON v.id = a.exam_version_id
				LEFT JOIN attempts att ON att.assignment_id = a.id AND att.student_id = m.student_id
				WHERE a.is_active = TRUE
				  AND c.archived_at IS NULL
				  AND u.role = 'student'
				  AND u.status = 'active'
				  AND a.due_at IS NOT NULL
				  AND a.due_at > ?
				  AND a.due_at <= ?
				  AND (att.id IS NULL OR att.status NOT IN ('submitted', 'timed_out'))
				ORDER BY a.due_at ASC, a.id ASC, m.student_id ASC
				""",
				DeadlineReminderRepository::mapCandidate,
				Timestamp.from(windowStartExclusive),
				Timestamp.from(windowEndInclusive));
	}

	public List<DeadlineReminderCandidateRow> findUnsubmittedDueWithinWindowForStudent(
			long studentId,
			Instant windowStartExclusive,
			Instant windowEndInclusive) {
		return jdbc.query("""
				SELECT m.student_id AS student_id,
				       a.id AS assignment_id,
				       a.classroom_id AS classroom_id,
				       c.name AS classroom_raw_name,
				       t.full_name AS teacher_name,
				       v.title AS assignment_title,
				       a.due_at AS due_at,
				       att.id AS attempt_id,
				       att.status AS attempt_status
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN classroom_members m ON m.classroom_id = c.id
				JOIN users u ON u.id = m.student_id
				JOIN users t ON t.id = c.teacher_id
				JOIN exam_versions v ON v.id = a.exam_version_id
				LEFT JOIN attempts att ON att.assignment_id = a.id AND att.student_id = m.student_id
				WHERE m.student_id = ?
				  AND a.is_active = TRUE
				  AND c.archived_at IS NULL
				  AND u.role = 'student'
				  AND u.status = 'active'
				  AND a.due_at IS NOT NULL
				  AND a.due_at > ?
				  AND a.due_at <= ?
				  AND (att.id IS NULL OR att.status NOT IN ('submitted', 'timed_out'))
				ORDER BY a.due_at ASC, a.id ASC
				""",
				DeadlineReminderRepository::mapCandidate,
				studentId,
				Timestamp.from(windowStartExclusive),
				Timestamp.from(windowEndInclusive));
	}

	private static DeadlineReminderCandidateRow mapCandidate(ResultSet rs, int rowNum) throws SQLException {
		Number attemptId = (Number) rs.getObject("attempt_id");
		Timestamp dueTs = rs.getTimestamp("due_at");
		return new DeadlineReminderCandidateRow(
				rs.getLong("student_id"),
				rs.getLong("assignment_id"),
				rs.getLong("classroom_id"),
				rs.getString("classroom_raw_name"),
				rs.getString("teacher_name"),
				rs.getString("assignment_title"),
				dueTs == null ? null : dueTs.toInstant(),
				attemptId == null ? null : attemptId.longValue(),
				rs.getString("attempt_status")
		);
	}

	public record DeadlineReminderCandidateRow(
			long studentId,
			long assignmentId,
			long classroomId,
			String classroomRawName,
			String teacherName,
			String assignmentTitle,
			Instant dueAt,
			Long attemptId,
			String attemptStatus
	) {
	}
}
