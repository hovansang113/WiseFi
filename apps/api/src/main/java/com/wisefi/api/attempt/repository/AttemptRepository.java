package com.wisefi.api.attempt.repository;

import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<AttemptEntity, Long> {
	Optional<AttemptEntity> findByAssignmentIdAndStudentId(long assignmentId, long studentId);
}
