package com.wisefi.api.class_management.entity;

import java.time.Instant;
import com.wisefi.api.user.entity.UserEntity;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "classroom_members")
public class ClassroomMemberEntity {
    @EmbeddedId
    private ClassroomMemberId id;

    @MapsId("classroomId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classroom_id", nullable = false)
    private ClassroomEntity classroom;

    @MapsId("studentId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private UserEntity student;

    @Column(name = "joined_at", nullable = false, insertable = false, updatable = false)
    private Instant joinedAt;

    protected ClassroomMemberEntity() {}

    public ClassroomMemberEntity(ClassroomMemberId id, ClassroomEntity classroom, UserEntity student) {
        this.id = id;
        this.classroom = classroom;
        this.student = student;
    }

    public Instant getJoinedAt() { return joinedAt; }
}
