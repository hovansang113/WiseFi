package com.wisefi.api.assignment.repository;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

public interface AssignmentRepository extends JpaRepository<AssignmentEntity, Long> {
	boolean existsByClassroomIdAndExamVersionId(long classroomId, long examVersionId);

	@Query("select case when count(a) > 0 then true else false end from AssignmentEntity a join ClassroomEntity c on c.id = a.classroomId where a.id = :assignmentId and c.teacherId = :teacherId")
	boolean existsOwnedByTeacher(@Param("assignmentId") long assignmentId, @Param("teacherId") long teacherId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from AssignmentEntity a join ClassroomEntity c on c.id = a.classroomId where a.id = :assignmentId and c.teacherId = :teacherId")
	Optional<AssignmentEntity> findOwnedForUpdate(
			@Param("assignmentId") long assignmentId, @Param("teacherId") long teacherId);

	@Query("select count(t) from AttemptEntity t where t.assignmentId = :assignmentId and t.startedAt is not null")
	long countStartedAttempts(@Param("assignmentId") long assignmentId);
}
