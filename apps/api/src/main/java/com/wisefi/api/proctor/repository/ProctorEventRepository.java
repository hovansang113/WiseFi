package com.wisefi.api.proctor.repository;

import java.util.Optional;
import java.time.Instant;

import com.wisefi.api.proctor.entity.ProctorEventEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProctorEventRepository extends JpaRepository<ProctorEventEntity, Long> {
	Optional<ProctorEventEntity> findByAttemptIdAndClientEventId(long attemptId, String clientEventId);

	long countByAttemptIdAndReceivedAtAfter(long attemptId, Instant since);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select event from ProctorEventEntity event where event.id = :eventId and event.attemptId = :attemptId and event.eventType = 'multiple_faces'")
	Optional<ProctorEventEntity> findMultipleFacesForUpdate(
			@Param("eventId") long eventId, @Param("attemptId") long attemptId);
}
