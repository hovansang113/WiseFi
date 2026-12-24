package com.wisefi.api.grading.pii;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.springframework.stereotype.Service;

@Service
public class PiiSafeAiGradingGateway {
	private final PiiAnonymizerService anonymizer;
	private final AiGradingQueuePort queuePort;
	private final AiGradingAuditLogger auditLogger;
	private final ConcurrentLinkedQueue<PendingRetryEntry> retryBuffer = new ConcurrentLinkedQueue<>();

	public PiiSafeAiGradingGateway(
			PiiAnonymizerService anonymizer,
			AiGradingQueuePort queuePort,
			AiGradingAuditLogger auditLogger) {
		this.anonymizer = anonymizer;
		this.queuePort = queuePort;
		this.auditLogger = auditLogger;
	}

	public DispatchResult submitToAiQueue(GradingSubmissionInput input) {
		try {
			AnonymizedGradingJob job = anonymizer.anonymize(input);
			queuePort.enqueue(job);
			auditLogger.logAnonymizedAndQueued(
					job.correlationId(),
					job.studentIdToken(),
					job.sanitizedAnswers().size()
			);
			return DispatchResult.queued(job.correlationId(), job.studentIdToken());
		} catch (RuntimeException failure) {
			// AC3: Fail-closed — block outbound AI submission, log anonymized failure for retry, never leak raw PII.
			String retryId = "retry_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
			String opaqueJobRef = "attempt_ref_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
			String reasonCode = failure instanceof PiiAnonymizationException piiEx
					? piiEx.reasonCode().name()
					: "UNEXPECTED_ANONYMIZATION_ERROR";

			List<String> sensitiveValues = collectSensitiveValues(input);
			auditLogger.logAnonymizationBlockedForRetry(
					retryId,
					opaqueJobRef,
					reasonCode,
					failure.getMessage(),
					sensitiveValues
			);

			if (input != null && input.attemptId() > 0) {
				retryBuffer.add(new PendingRetryEntry(
						retryId,
						opaqueJobRef,
						input.attemptId(),
						input.assignmentId(),
						reasonCode,
						Instant.now()
				));
			}

			return DispatchResult.blockedForRetry(retryId, opaqueJobRef, reasonCode);
		}
	}

	public TeacherGradingDraftView receiveAiDraftForTeacher(AiDraftGradingResult draft) {
		TeacherGradingDraftView view = anonymizer.restoreForTeacher(draft);
		auditLogger.logDraftRestoredForTeacher(draft.correlationId(), draft.studentIdToken());
		return view;
	}

	public List<PendingRetryEntry> pendingRetries() {
		return List.copyOf(retryBuffer);
	}

	private static List<String> collectSensitiveValues(GradingSubmissionInput input) {
		if (input == null) return List.of();
		List<String> values = new ArrayList<>(3);
		if (input.studentFullName() != null && !input.studentFullName().isBlank()) {
			values.add(input.studentFullName());
		}
		if (input.studentEmail() != null && !input.studentEmail().isBlank()) {
			values.add(input.studentEmail());
		}
		if (input.studentId() != null) {
			values.add(String.valueOf(input.studentId()));
		}
		return values;
	}

	public record DispatchResult(
			boolean queued,
			boolean retryScheduled,
			String correlationId,
			String studentIdToken,
			String retryId,
			String reasonCode
	) {
		public static DispatchResult queued(String correlationId, String studentIdToken) {
			return new DispatchResult(true, false, correlationId, studentIdToken, null, null);
		}

		public static DispatchResult blockedForRetry(String retryId, String opaqueJobRef, String reasonCode) {
			return new DispatchResult(false, true, null, opaqueJobRef, retryId, reasonCode);
		}
	}

	public record PendingRetryEntry(
			String retryId,
			String opaqueJobRef,
			long attemptId,
			long assignmentId,
			String reasonCode,
			Instant failedAt
	) {
	}
}
