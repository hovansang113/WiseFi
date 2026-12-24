package com.wisefi.api.assignment.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "assignments")
public class AssignmentEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "classroom_id", nullable = false)
	private long classroomId;

	@Column(name = "exam_version_id", nullable = false)
	private long examVersionId;

	@Column(nullable = false, length = 32)
	private String mode;

	@Column(name = "duration_seconds")
	private Integer durationSeconds;

	@Column(name = "assigned_at", nullable = false, insertable = false, updatable = false)
	private Instant assignedAt;

	protected AssignmentEntity() {
	}

	public Long getId() {
		return id;
	}

	public long getClassroomId() {
		return classroomId;
	}

	public long getExamVersionId() {
		return examVersionId;
	}

	public String getMode() {
		return mode;
	}

	public Integer getDurationSeconds() {
		return durationSeconds;
	}

	public Instant getAssignedAt() {
		return assignedAt;
	}
}
