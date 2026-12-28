package com.wisefi.api.submission.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class StudentSubmissionRepository {
	private final JdbcTemplate jdbc;

	public StudentSubmissionRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<SubmissionRow> findSubmissionForStudent(long studentId, long assignmentId) {
		List<SubmissionRow> rows = jdbc.query("""
				SELECT a.id AS assignment_id,
				       a.classroom_id AS classroom_id,
				       c.name AS classroom_raw_name,
				       t.full_name AS teacher_name,
				       v.title AS title,
				       a.mode AS mode,
				       att.id AS attempt_id,
				       att.status AS attempt_status,
				       att.started_at AS started_at,
				       att.deadline_at AS deadline_at,
				       att.submitted_at AS submitted_at,
				       res.grading_status AS grading_status,
				       res.score AS score,
				       res.correct_count AS correct_count,
				       res.incorrect_count AS incorrect_count,
				       res.blank_count AS blank_count,
				       res.item_results AS item_results_json,
				       res.topic_analysis AS topic_analysis_json,
				       res.analysis_status AS analysis_status,
				       res.graded_at AS graded_at,
				       v.questions AS questions_json,
				       CASE WHEN att.status IN ('submitted', 'timed_out') AND res.grading_status = 'ready'
				            THEN v.answer_key END AS answer_key_json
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
				""",
				StudentSubmissionRepository::mapRow,
				studentId,
				studentId,
				assignmentId);
		return rows.stream().findFirst();
	}

	private static SubmissionRow mapRow(ResultSet rs, int rowNum) throws SQLException {
		Number attemptId = (Number) rs.getObject("attempt_id");
		Number correctCount = (Number) rs.getObject("correct_count");
		Number incorrectCount = (Number) rs.getObject("incorrect_count");
		Number blankCount = (Number) rs.getObject("blank_count");
		return new SubmissionRow(
				rs.getLong("assignment_id"),
				rs.getLong("classroom_id"),
				rs.getString("classroom_raw_name"),
				rs.getString("teacher_name"),
				rs.getString("title"),
				rs.getString("mode"),
				attemptId == null ? null : attemptId.longValue(),
				rs.getString("attempt_status"),
				toInstant(rs.getTimestamp("started_at")),
				toInstant(rs.getTimestamp("deadline_at")),
				toInstant(rs.getTimestamp("submitted_at")),
				rs.getString("grading_status"),
				rs.getBigDecimal("score"),
				correctCount == null ? null : correctCount.intValue(),
				incorrectCount == null ? null : incorrectCount.intValue(),
				blankCount == null ? null : blankCount.intValue(),
				rs.getString("item_results_json"),
				rs.getString("topic_analysis_json"),
				rs.getString("analysis_status"),
				toInstant(rs.getTimestamp("graded_at")),
				rs.getString("questions_json"),
				rs.getString("answer_key_json")
		);
	}

	private static Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

	public record SubmissionRow(
			long assignmentId,
			long classroomId,
			String classroomRawName,
			String teacherName,
			String title,
			String mode,
			Long attemptId,
			String attemptStatus,
			Instant startedAt,
			Instant deadlineAt,
			Instant submittedAt,
			String gradingStatus,
			BigDecimal score,
			Integer correctCount,
			Integer incorrectCount,
			Integer blankCount,
			String itemResultsJson,
			String topicAnalysisJson,
			String analysisStatus,
			Instant gradedAt,
			String questionsJson,
			String answerKeyJson
	) {
	}
}
