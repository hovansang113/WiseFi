package com.wisefi.api.progress.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "student_self_practice_attempts")
public class SelfPracticeAttemptEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "attempt_id", nullable = false, updatable = false)
	private long attemptId;

	@Column(name = "student_id", nullable = false, updatable = false)
	private long studentId;

	@Column(name = "assignment_id", nullable = false, updatable = false)
	private long assignmentId;

	@Column(name = "topic_label", nullable = false, length = 160, updatable = false)
	private String topicLabel;

	@Column(name = "is_correct", nullable = false, updatable = false)
	private boolean correct;

	@Column(name = "practiced_at", nullable = false, insertable = false, updatable = false)
	private Instant practicedAt;

	protected SelfPracticeAttemptEntity() {
	}

	public Long getId() {
		return id;
	}

	public long getAttemptId() {
		return attemptId;
	}

	public long getStudentId() {
		return studentId;
	}

	public long getAssignmentId() {
		return assignmentId;
	}

	public String getTopicLabel() {
		return topicLabel;
	}

	public boolean isCorrect() {
		return correct;
	}

	public Instant getPracticedAt() {
		return practicedAt;
	}
}
