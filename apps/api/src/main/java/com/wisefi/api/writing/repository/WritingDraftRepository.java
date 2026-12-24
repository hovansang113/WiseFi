package com.wisefi.api.writing.repository;

import java.util.Optional;

import com.wisefi.api.writing.entity.WritingDraftEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WritingDraftRepository extends JpaRepository<WritingDraftEntity, Long> {
	Optional<WritingDraftEntity> findByStudentIdAndAssignmentId(long studentId, long assignmentId);
}
