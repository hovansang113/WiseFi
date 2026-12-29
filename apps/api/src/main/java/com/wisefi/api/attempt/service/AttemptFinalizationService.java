package com.wisefi.api.attempt.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.grading.service.AutomaticGradingService;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Safely finalizes expired exam attempts using pessimistic locking and the exam deadline
 * as the official cutoff timestamp.
 */
@Service
@EnableScheduling
public class AttemptFinalizationService {
	private static final Logger LOG = LoggerFactory.getLogger(AttemptFinalizationService.class);
	private final AttemptRepository attempts;
	private final AutomaticGradingService grading;
	private final TransactionTemplate transactions;
	private final WritingDraftRepository drafts;
	private final ObjectMapper mapper;
	private final Clock clock = Clock.systemUTC();

	public AttemptFinalizationService(AttemptRepository attempts, AutomaticGradingService grading,
			TransactionTemplate transactions, WritingDraftRepository drafts, ObjectMapper mapper) {
		this.attempts = attempts;
		this.grading = grading;
		this.transactions = transactions;
		this.drafts = drafts;
		this.mapper = mapper;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public AttemptEntity finalizeLockedAttempt(AttemptEntity attempt, String status, Instant cutoff,
			Integer remainingSeconds) {
		if (!attempt.isFinalized()) {
			// Capture the server-saved writing in the same transaction as finalization.
			// Later reads must not use a mutable draft as the submitted original.
			ObjectNode answers = (ObjectNode) mapper.readTree(attempt.getAnswers());
			String writing = drafts.findByStudentIdAndAssignmentId(attempt.getStudentId(), attempt.getAssignmentId())
					.map(draft -> draft.getContent()).orElse("");
			answers.put("__writing", writing);
			attempt.saveProgress(mapper.writeValueAsString(answers), remainingSeconds);
		}
		attempt.finalizeAttempt(status, cutoff, remainingSeconds);
		attempts.saveAndFlush(attempt);
		grading.gradeFinalizedAttempt(attempt);
		return attempt;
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
		return finalizeLockedAttempt(locked, "timed_out", cutoff, 0);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void finalizeExpiredForStudent(long studentId) {
		Instant now = Instant.now(clock);
		List<Long> expired = attempts.findExpiredInProgressAttemptIdsByStudentId(studentId, now);
		for (long attemptId : expired) {
			finalizeIfExpiredInternal(attemptId);
		}
	}

	@Scheduled(initialDelayString = "${wisefi.attempt-expiration-poll-ms:15000}",
			fixedDelayString = "${wisefi.attempt-expiration-poll-ms:15000}")
	public void finalizeAllExpiredAttempts() {
		Instant now = Instant.now(clock);
		List<Long> expired = attempts.findExpiredInProgressAttemptIds(now);
		for (long attemptId : expired) {
			try {
				transactions.executeWithoutResult(transaction -> finalizeIfExpiredInternal(attemptId));
			} catch (RuntimeException failure) {
				LOG.warn("Could not finalize expired attempt {} ({})", attemptId, failure.getClass().getSimpleName());
			}
		}
	}
}
