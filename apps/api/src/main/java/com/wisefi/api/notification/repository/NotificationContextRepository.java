package com.wisefi.api.notification.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationContextRepository {
	private final JdbcTemplate jdbc;

	public NotificationContextRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<String> findUserFullName(long userId) {
		List<String> names = jdbc.query(
				"SELECT full_name FROM users WHERE id = ?",
				(rs, rowNum) -> rs.getString("full_name"),
				userId);
		return names.stream().findFirst();
	}

	public Optional<String> findClassroomRawName(long classroomId) {
		List<String> names = jdbc.query(
				"SELECT name FROM classrooms WHERE id = ?",
				(rs, rowNum) -> rs.getString("name"),
				classroomId);
		return names.stream().findFirst();
	}

	public List<Long> findActiveStudentIdsInClassroom(long classroomId) {
		return jdbc.query("""
				SELECT m.student_id
				FROM classroom_members m
				JOIN users u ON u.id = m.student_id
				JOIN classrooms c ON c.id = m.classroom_id
				WHERE m.classroom_id = ?
				  AND c.archived_at IS NULL
				  AND u.role = 'student'
				  AND u.status = 'active'
				ORDER BY m.student_id
				""",
				(rs, rowNum) -> rs.getLong("student_id"),
				classroomId);
	}

	public Optional<AssignmentContextRow> findAssignmentContext(long assignmentId) {
		List<AssignmentContextRow> rows = jdbc.query("""
				SELECT a.id AS assignment_id,
				       a.classroom_id AS classroom_id,
				       c.name AS classroom_raw_name,
				       c.teacher_id AS teacher_id,
				       t.full_name AS teacher_name,
				       v.title AS assignment_title,
				       a.mode AS mode,
				       a.due_at AS due_at
				FROM assignments a
				JOIN classrooms c ON c.id = a.classroom_id
				JOIN users t ON t.id = c.teacher_id
				JOIN exam_versions v ON v.id = a.exam_version_id
				WHERE a.id = ?
				""",
				(rs, rowNum) -> new AssignmentContextRow(
						rs.getLong("assignment_id"),
						rs.getLong("classroom_id"),
						rs.getString("classroom_raw_name"),
						rs.getLong("teacher_id"),
						rs.getString("teacher_name"),
						rs.getString("assignment_title"),
						rs.getString("mode"),
						rs.getTimestamp("due_at") == null ? null : rs.getTimestamp("due_at").toInstant()),
				assignmentId);
		return rows.stream().findFirst();
	}

	public List<AttemptRecipientRow> findAttemptsByIds(Collection<Long> attemptIds) {
		if (attemptIds == null || attemptIds.isEmpty()) {
			return List.of();
		}
		String placeholders = attemptIds.stream().map(id -> "?").collect(Collectors.joining(", "));
		Object[] params = attemptIds.toArray();
		return jdbc.query("""
				SELECT att.id AS attempt_id,
				       att.assignment_id AS assignment_id,
				       att.student_id AS student_id,
				       a.mode AS assignment_mode
				FROM attempts att
				JOIN assignments a ON a.id = att.assignment_id
				JOIN users u ON u.id = att.student_id
				WHERE att.id IN (%s)
				  AND u.role = 'student'
				  AND u.status = 'active'
				ORDER BY att.id
				""".formatted(placeholders),
				(rs, rowNum) -> new AttemptRecipientRow(
						rs.getLong("attempt_id"),
						rs.getLong("assignment_id"),
						rs.getLong("student_id"),
						rs.getString("assignment_mode")),
				params);
	}

	public static String extractClassroomCode(String rawName, long classroomId) {
		if (rawName != null) {
			int sep = rawName.indexOf("·");
			if (sep > 0) {
				String prefix = rawName.substring(0, sep).trim();
				if (!prefix.isEmpty() && prefix.length() <= 16) {
					return prefix;
				}
			}
			String trimmed = rawName.trim();
			if (!trimmed.isEmpty() && trimmed.length() <= 12 && !trimmed.contains(" ")) {
				return trimmed.toUpperCase(Locale.ROOT);
			}
		}
		return "CLS-" + classroomId;
	}

	public record AssignmentContextRow(
			long assignmentId,
			long classroomId,
			String classroomRawName,
			long teacherId,
			String teacherName,
			String assignmentTitle,
			String mode,
			Instant dueAt
	) {
	}

	public record AttemptRecipientRow(
			long attemptId,
			long assignmentId,
			long studentId,
			String assignmentMode
	) {
	}
}
