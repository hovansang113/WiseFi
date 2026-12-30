package com.wisefi.api.attempt.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttemptRepository extends JpaRepository<AttemptEntity, Long> {
	@Modifying
	@Query(value = "update attempts set listening_plays_used = listening_plays_used + 1 where id = :id",
			nativeQuery = true)
	void consumeListeningPlay(@Param("id") long id);

	Optional<AttemptEntity> findByAssignmentIdAndStudentId(long assignmentId, long studentId);

	@Query("""
			select a.id from AttemptEntity a
			where a.assignmentId = :assignmentId and a.status in ('submitted', 'timed_out')
			order by a.id
			""")
	List<Long> findSubmittedAttemptIdsByAssignmentId(@Param("assignmentId") long assignmentId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from AttemptEntity a where a.assignmentId = :assignmentId and a.studentId = :studentId")
	Optional<AttemptEntity> findWithLockByAssignmentIdAndStudentId(
			@Param("assignmentId") long assignmentId, @Param("studentId") long studentId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from AttemptEntity a where a.id = :id")
	Optional<AttemptEntity> findByIdWithLock(@Param("id") long id);

	@Query("""
			select a.id from AttemptEntity a
			where a.status = 'in_progress'
				and a.deadlineAt is not null
				and a.deadlineAt <= :now
			""")
	List<Long> findExpiredInProgressAttemptIds(@Param("now") Instant now);

	@Query("""
			select a.id from AttemptEntity a
			where a.studentId = :studentId
				and a.status = 'in_progress'
				and a.deadlineAt is not null
				and a.deadlineAt <= :now
			""")
	List<Long> findExpiredInProgressAttemptIdsByStudentId(
			@Param("studentId") long studentId, @Param("now") Instant now);
}
