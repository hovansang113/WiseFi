package com.wisefi.api.pre_exam.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class StudentPreExamRepository {
	private final JdbcTemplate jdbc;

	public StudentPreExamRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<PreExamAssignmentRow> findAssignmentForStudent(long studentId, long assignmentId) {
		List<PreExamAssignmentRow> rows = jdbc.query("""
				SELECT a.id AS assignment_id,
				       a.classroom_id AS classroom_id,
				       c.name AS classroom_raw_name,
				       t.full_name AS teacher_name,
				       v.title AS title,
				       v.exam_layout AS exam_layout,
				       v.questions AS questions_json,
				       a.mode AS mode,
				       a.duration_seconds AS duration_seconds,
				       a.assigned_at AS assigned_at,
				       a.due_at AS due_at,
				       a.monitor_tab AS monitor_tab,
				       a.recording_required AS recording_required,
			       a.monitor_camera AS monitor_camera,
			       a.monitor_fullscreen AS monitor_fullscreen,
				       att.id AS attempt_id,
				       att.status AS attempt_status,
				       res.grading_status AS grading_status
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN classroom_members m ON m.classroom_id = c.id AND m.student_id = ?
				JOIN users u ON u.id = m.student_id AND u.role = 'student' AND u.status = 'active'
				JOIN users t ON t.id = c.teacher_id
				JOIN exam_versions v ON v.id = a.exam_version_id
				LEFT JOIN attempts att ON att.assignment_id = a.id AND att.student_id = ?
				LEFT JOIN attempt_results res ON res.attempt_id = att.id
				WHERE a.id = ?
				  AND c.archived_at IS NULL
				  AND (a.is_active = TRUE OR att.started_at IS NOT NULL)
				""",
				StudentPreExamRepository::mapRow,
				studentId,
				studentId,
				assignmentId);
		return rows.stream().findFirst();
	}

	private static PreExamAssignmentRow mapRow(ResultSet rs, int rowNum) throws SQLException {
		Number duration = (Number) rs.getObject("duration_seconds");
		Number attemptId = (Number) rs.getObject("attempt_id");
		return new PreExamAssignmentRow(
				rs.getLong("assignment_id"),
				rs.getLong("classroom_id"),
				rs.getString("classroom_raw_name"),
				rs.getString("teacher_name"),
				rs.getString("title"),
				rs.getString("exam_layout"),
				rs.getString("questions_json"),
				rs.getString("mode"),
				duration == null ? null : duration.intValue(),
				toInstant(rs.getTimestamp("assigned_at")),
				null,
				toInstant(rs.getTimestamp("due_at")),
				rs.getBoolean("monitor_tab"),
				rs.getBoolean("recording_required"),
				rs.getBoolean("monitor_camera"),
				rs.getBoolean("monitor_fullscreen"),
				attemptId == null ? null : attemptId.longValue(),
				rs.getString("attempt_status"),
				rs.getString("grading_status")
		);
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	public record PreExamAssignmentRow(
			long assignmentId,
			long classroomId,
			String classroomRawName,
			String teacherName,
			String title,
			String examLayoutJson,
			String questionsJson,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			Instant scheduledStartAt,
			Instant dueAt,
			boolean monitorTab,
			boolean recordingRequired,
			boolean monitorCamera,
			boolean monitorFullscreen,
			Long attemptId,
			String attemptStatus,
			String gradingStatus
	) {
	}
}
