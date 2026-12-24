package com.wisefi.api.assignment.repository;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<AssignmentEntity, Long> {
	boolean existsByClassroomIdAndExamVersionId(long classroomId, long examVersionId);
}
