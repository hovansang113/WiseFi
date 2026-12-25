package com.wisefi.api.attempt.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Safely finalizes expired exam attempts using pessimistic locking and the exam deadline
 * as the official cutoff timestamp.
 */
@Service
@EnableScheduling
public class AttemptFinalizationService {
	private final AttemptRepository attempts;
	private final Clock clock;

	@Autowired
	public AttemptFinalizationService(AttemptRepository attempts) {
		this(attempts, Clock.systemUTC());
	}

	AttemptFinalizationService(AttemptRepository attempts, Clock clock) {
		this.attempts = attempts;
		this.clock = clock;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public AttemptEntity finalizeIfExpired(long attemptId) {
		return finalizeIfExpiredInternal(attemptId);
	}

	private AttemptEntity finalizeIfExpiredInternal(long attemptId) {
		AttemptEntity locked = attempts.findByIdWithLock(attemptId).orElse(null);
		if (locked == null || locked.isFinalized()) {
			return locked;
		}
		Instant now = Instant.now(clock);
		if (!locked.isExpired(now)) {
			return locked;
		}
		Instant cutoff = locked.getDeadlineAt() != null ? locked.getDeadlineAt() : now;
		locked.finalizeAttempt("timed_out", cutoff, 0);
		return attempts.saveAndFlush(locked);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void finalizeExpiredForStudent(long studentId) {
		Instant now = Instant.now(clock);
		List<AttemptEntity> expired = attempts.findExpiredInProgressAttemptsByStudentId(studentId, now);
		for (AttemptEntity attempt : expired) {
			finalizeIfExpiredInternal(attempt.getId());
		}
	}

	@Scheduled(fixedDelayString = "${wisefi.attempt-expiration-poll-ms:15000}")
	@Transactional
	public void finalizeAllExpiredAttempts() {
		Instant now = Instant.now(clock);
		List<AttemptEntity> expired = attempts.findExpiredInProgressAttempts(now);
		for (AttemptEntity attempt : expired) {
			try {
				finalizeIfExpiredInternal(attempt.getId());
			} catch (Exception ignored) {
				// Keep processing remaining expired attempts
			}
		}
	}
}
