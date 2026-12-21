package com.wisefi.api.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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

	protected AttemptEntity() {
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
}
