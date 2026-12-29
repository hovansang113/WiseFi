package com.wisefi.api.attempt.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttemptResultRepository extends JpaRepository<AttemptResultEntity, Long> {
	@Query("""
			select a.id from AttemptEntity a
			where a.status in ('submitted', 'timed_out')
				and not exists (select r.attemptId from AttemptResultEntity r where r.attemptId = a.id)
			order by a.id
			""")
	List<Long> findUnscoredAttempts(Pageable page);

	@Query("""
			select r.attemptId from AttemptResultEntity r where r.analysisStatus = 'queued' order by r.attemptId
			""")
	List<Long> findQueuedAnalysis(Pageable page);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from AttemptResultEntity r where r.attemptId = :attemptId and r.analysisStatus = 'queued'")
	Optional<AttemptResultEntity> lockQueuedAnalysis(long attemptId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from AttemptResultEntity r where r.attemptId = :attemptId")
	Optional<AttemptResultEntity> findByIdWithLock(long attemptId);

	@Query("""
			select r.attemptId from AttemptResultEntity r
			where r.reviewStatus = 'approved' and r.teacherScore is not null and r.attemptId in (
				select a.id from AttemptEntity a where a.assignmentId = :assignmentId
					and a.status in ('submitted', 'timed_out')
			)
			order by r.attemptId
			""")
	List<Long> findApprovedAttemptIdsForAssignment(@Param("assignmentId") long assignmentId);

	@Modifying
	@Query("""
			update AttemptResultEntity r set r.reviewStatus = 'sent', r.releasedAt = :now
			where r.reviewStatus = 'approved' and r.teacherScore is not null and r.attemptId in (
				select a.id from AttemptEntity a where a.assignmentId = :assignmentId
					and a.status in ('submitted', 'timed_out')
			)
			""")
	int releaseApprovedResults(long assignmentId, Instant now);

	@Modifying
	@Query("""
			update AttemptResultEntity r
			set r.resultsViewedAt = :viewedAt
			where r.attemptId = :attemptId and r.resultsViewedAt is null
			""")
	int markResultsViewedIfUnset(@Param("attemptId") long attemptId, @Param("viewedAt") Instant viewedAt);
}
