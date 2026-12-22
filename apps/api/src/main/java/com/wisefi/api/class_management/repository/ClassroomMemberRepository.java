package com.wisefi.api.class_management.repository;

import com.wisefi.api.class_management.entity.ClassroomMemberEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassroomMemberRepository extends JpaRepository<ClassroomMemberEntity, ClassroomMemberId> {
}
