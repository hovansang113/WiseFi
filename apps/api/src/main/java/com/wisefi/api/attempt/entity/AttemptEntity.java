package com.wisefi.api.attempt.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "attempts")
public class AttemptEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "assignment_id", nullable = false)
	private long assignmentId;

	@Column(name = "classroom_id", nullable = false)
	private long classroomId;

	@Column(name = "student_id", nullable = false)
	private long studentId;

	@Column(nullable = false, length = 32)
	private String status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private String answers;

	@Column(name = "save_revision", nullable = false)
	private int saveRevision;

	@Column(name = "started_at")
	private Instant startedAt;

	@Column(name = "deadline_at")
	private Instant deadlineAt;

	@Column(name = "submitted_at")
	private Instant submittedAt;

	@Column(name = "remaining_seconds")
	private Integer remainingSeconds;

	@Column(name = "listening_plays_used", nullable = false, insertable = false, updatable = false)
	private int listeningPlaysUsed;

	protected AttemptEntity() {
	}

	private AttemptEntity(
			long assignmentId,
			long classroomId,
			long studentId,
			String status,
			String answers,
			int saveRevision,
			Instant startedAt,
			Instant deadlineAt,
			Integer remainingSeconds) {
		this.assignmentId = assignmentId;
		this.classroomId = classroomId;
		this.studentId = studentId;
		this.status = status;
		this.answers = answers;
		this.saveRevision = saveRevision;
		this.startedAt = startedAt;
		this.deadlineAt = deadlineAt;
		this.remainingSeconds = remainingSeconds;
	}

	public static AttemptEntity start(
			long assignmentId,
			long classroomId,
			long studentId,
			Instant startedAt,
			Instant deadlineAt,
			Integer remainingSeconds) {
		return new AttemptEntity(
				assignmentId,
				classroomId,
				studentId,
				"in_progress",
				"{}",
				0,
				startedAt,
				deadlineAt,
				remainingSeconds);
	}

	public static AttemptEntity importedSubmission(long assignmentId, long classroomId, long studentId,
			String answersJson, Instant submittedAt) {
		AttemptEntity attempt = new AttemptEntity(assignmentId, classroomId, studentId, "submitted",
				answersJson, 1, submittedAt, null, null);
		attempt.submittedAt = submittedAt;
		return attempt;
	}

	public static AttemptEntity start(
			long assignmentId,
			long classroomId,
			long studentId,
			Instant startedAt,
			Integer remainingSeconds) {
		return start(assignmentId, classroomId, studentId, startedAt, null, remainingSeconds);
	}

	public void transitionToInProgress(Instant startedAt, Instant deadlineAt, Integer remainingSeconds) {
		if ("awaiting_permission".equals(this.status)) {
			this.status = "in_progress";
			this.startedAt = startedAt;
			if (this.deadlineAt == null) {
				this.deadlineAt = deadlineAt;
			}
			if (this.remainingSeconds == null) {
				this.remainingSeconds = remainingSeconds;
			}
		}
	}

	public void transitionToInProgress(Instant startedAt, Integer remainingSeconds) {
		transitionToInProgress(startedAt, null, remainingSeconds);
	}

	public boolean isFinalized() {
		return "submitted".equals(this.status) || "timed_out".equals(this.status);
	}

	public boolean isExpired(Instant now) {
		return "in_progress".equals(this.status)
				&& this.deadlineAt != null
				&& now != null
				&& !now.isBefore(this.deadlineAt);
	}

	public void saveProgress(String answersJson, Integer remainingSeconds) {
		if (answersJson != null && !answersJson.equals(this.answers)) {
			this.answers = answersJson;
			this.saveRevision += 1;
		}
		if (remainingSeconds != null) {
			this.remainingSeconds = Math.max(0, remainingSeconds);
		}
	}

	public void finalizeAttempt(String finalStatus, Instant submittedAt, Integer remainingSeconds) {
		if (isFinalized()) {
			return;
		}
		this.status = finalStatus;
		this.submittedAt = submittedAt;
		if (remainingSeconds != null) {
			this.remainingSeconds = Math.max(0, remainingSeconds);
		}
	}

	public Long getId() {
		return id;
	}

	public long getAssignmentId() {
		return assignmentId;
	}

	public long getClassroomId() {
		return classroomId;
	}

	public long getStudentId() {
		return studentId;
	}

	public String getStatus() {
		return status;
	}

	public String getAnswers() {
		return answers;
	}

	public int getSaveRevision() {
		return saveRevision;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getDeadlineAt() {
		return deadlineAt;
	}

	public Instant getSubmittedAt() {
		return submittedAt;
	}

	public Integer getRemainingSeconds() {
		return remainingSeconds;
	}

	public int getListeningPlaysUsed() {
		return listeningPlaysUsed;
	}

}
