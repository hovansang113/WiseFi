package com.wisefi.api.class_management.entity;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Embeddable;

@Embeddable
public class ClassroomMemberId implements Serializable {
    private Long classroomId;
    private Long studentId;

    protected ClassroomMemberId() {}

    public ClassroomMemberId(Long classroomId, Long studentId) {
        this.classroomId = classroomId;
        this.studentId = studentId;
    }

    public Long getClassroomId() { return classroomId; }
    public Long getStudentId() { return studentId; }

    @Override public boolean equals(Object value) {
        if (this == value) return true;
        if (!(value instanceof ClassroomMemberId other)) return false;
        return Objects.equals(classroomId, other.classroomId) && Objects.equals(studentId, other.studentId);
    }

    @Override public int hashCode() { return Objects.hash(classroomId, studentId); }
}
