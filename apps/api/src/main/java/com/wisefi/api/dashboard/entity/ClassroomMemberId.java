package com.wisefi.api.dashboard.entity;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ClassroomMemberId implements Serializable {
	@Column(name = "classroom_id", nullable = false)
	private long classroomId;

	@Column(name = "student_id", nullable = false)
	private long studentId;

	protected ClassroomMemberId() {
	}

	public ClassroomMemberId(long classroomId, long studentId) {
		this.classroomId = classroomId;
		this.studentId = studentId;
	}

	public long getClassroomId() {
		return classroomId;
	}

	public long getStudentId() {
		return studentId;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (!(o instanceof ClassroomMemberId that)) return false;
		return classroomId == that.classroomId && studentId == that.studentId;
	}

	@Override
	public int hashCode() {
		return Objects.hash(classroomId, studentId);
	}
}
