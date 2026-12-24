package com.wisefi.api.grading.pii;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.wisefi.api.grading.pii.PiiAnonymizationException.ReasonCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class PiiSafeAiGradingGatewayTests {
	private ObjectMapper mapper;
	private PiiTokenVault vault;
	private PiiAnonymizerService anonymizer;
	private AiGradingQueuePort queuePort;
	private AiGradingAuditLogger auditLogger;
	private PiiSafeAiGradingGateway gateway;
	private Logger logbackLogger;
	private ListAppender<ILoggingEvent> logAppender;

	@BeforeEach
	void setUp() {
		mapper = new ObjectMapper();
		vault = spy(new PiiTokenVault(mapper, ""));
		anonymizer = spy(new PiiAnonymizerService(vault));
		queuePort = mock(AiGradingQueuePort.class);
		auditLogger = new AiGradingAuditLogger();
		gateway = new PiiSafeAiGradingGateway(anonymizer, queuePort, auditLogger);

		logbackLogger = (Logger) LoggerFactory.getLogger(AiGradingAuditLogger.class);
		logAppender = new ListAppender<>();
		logAppender.start();
		logbackLogger.addAppender(logAppender);
	}

	@AfterEach
	void tearDown() {
		logbackLogger.detachAppender(logAppender);
	}

	@Test
	void ac1AndAc2AndAc4_anonymizesMetadataAndInlinePiiBeforeQueueAndRestoresForTeacherWithTokenOnlyLogs() {
		var submission = new GradingSubmissionInput(
				9001L,
				501L,
				104277L,
				"Hồ Văn Tiết",
				"tiet.ho@student.wisefi.vn",
				"general",
				Map.of(
						"essay_1",
						"Hello, my name is Hồ Văn Tiết (also written Ho Van Tiet). "
								+ "My student ID: 104277 and my email is tiet.ho@student.wisefi.vn. "
								+ "You can also reach my backup contact backup.tiet@gmail.com."
				)
		);

		var dispatch = gateway.submitToAiQueue(submission);

		assertTrue(dispatch.queued());
		assertFalse(dispatch.retryScheduled());
		assertNotNull(dispatch.correlationId());
		assertTrue(dispatch.studentIdToken().startsWith("[ANON_STUDENT_ID_"));

		var jobCaptor = ArgumentCaptor.forClass(AnonymizedGradingJob.class);
		verify(queuePort).enqueue(jobCaptor.capture());
		AnonymizedGradingJob queuedJob = jobCaptor.getValue();

		// AC1: Verify outbound AI payload contains anonymous tokens and ZERO raw PII
		String serializedOutboundJson = mapper.writeValueAsString(queuedJob);
		assertFalse(serializedOutboundJson.contains("Hồ Văn Tiết"));
		assertFalse(serializedOutboundJson.contains("Ho Van Tiet"));
		assertFalse(serializedOutboundJson.contains("tiet.ho@student.wisefi.vn"));
		assertFalse(serializedOutboundJson.contains("backup.tiet@gmail.com"));
		assertFalse(serializedOutboundJson.contains("104277"));
		assertTrue(queuedJob.sanitizedAnswers().get("essay_1").contains(queuedJob.studentNameToken()));
		assertTrue(queuedJob.sanitizedAnswers().get("essay_1").contains(queuedJob.studentEmailToken()));
		assertTrue(queuedJob.sanitizedAnswers().get("essay_1").contains(queuedJob.studentIdToken()));

		// AC2: AI returns draft referencing anonymous tokens -> automatically mapped back to real student identity for teacher
		var aiDraft = new AiDraftGradingResult(
				queuedJob.correlationId(),
				queuedJob.studentIdToken(),
				new BigDecimal("8.5"),
				queuedJob.studentNameToken() + " demonstrated clear argument structure.",
				Map.of(
						"essay_1",
						"Note for " + queuedJob.studentNameToken() + " (" + queuedJob.studentEmailToken()
								+ ", ID " + queuedJob.studentIdToken() + "): remove personal email signatures in formal essays."
				),
				Instant.parse("2026-12-24T04:00:00Z")
		);

		TeacherGradingDraftView teacherView = gateway.receiveAiDraftForTeacher(aiDraft);

		assertEquals(9001L, teacherView.attemptId());
		assertEquals(501L, teacherView.assignmentId());
		assertEquals(104277L, teacherView.studentId());
		assertEquals("Hồ Văn Tiết", teacherView.studentFullName());
		assertEquals("tiet.ho@student.wisefi.vn", teacherView.studentEmail());
		assertEquals("Hồ Văn Tiết demonstrated clear argument structure.", teacherView.overallFeedback());
		assertTrue(teacherView.itemFeedbacks().get("essay_1").contains("Hồ Văn Tiết"));
		assertTrue(teacherView.itemFeedbacks().get("essay_1").contains("tiet.ho@student.wisefi.vn"));
		assertTrue(teacherView.itemFeedbacks().get("essay_1").contains("104277"));

		// AC4: System logs contain anonymous token and ZERO PII
		List<String> formattedLogs = new ArrayList<>();
		for (ILoggingEvent event : logAppender.list) {
			formattedLogs.add(event.getFormattedMessage());
		}
		assertEquals(2, formattedLogs.size());
		for (String logLine : formattedLogs) {
			assertTrue(logLine.contains(queuedJob.studentIdToken()));
			assertFalse(logLine.contains("Hồ Văn Tiết"));
			assertFalse(logLine.contains("Ho Van Tiet"));
			assertFalse(logLine.contains("tiet.ho@student.wisefi.vn"));
			assertFalse(logLine.contains("104277"));
		}
	}

	@Test
	void ac3AndAc4_blocksOutboundAiSubmissionLogsErrorForRetryAndNeverLeaksPiiWhenAnonymizationFails() {
		doThrow(new PiiAnonymizationException(
				ReasonCode.VAULT_CRYPTO_FAILURE,
				"Simulated vault failure while processing Hồ Văn Tiết <tiet.ho@student.wisefi.vn> (104277)"
		)).when(vault).store(any(), any());

		var submission = new GradingSubmissionInput(
				9009L,
				509L,
				104277L,
				"Hồ Văn Tiết",
				"tiet.ho@student.wisefi.vn",
				"general",
				Map.of("essay_1", "Essay body by Hồ Văn Tiết")
		);

		var dispatch = gateway.submitToAiQueue(submission);

		// AC3: Outbound queue is strictly blocked and retry entry is recorded
		assertFalse(dispatch.queued());
		assertTrue(dispatch.retryScheduled());
		assertEquals("VAULT_CRYPTO_FAILURE", dispatch.reasonCode());
		verifyNoInteractions(queuePort);
		assertEquals(1, gateway.pendingRetries().size());
		assertEquals(9009L, gateway.pendingRetries().getFirst().attemptId());

		// AC4: Even error logs scrub any accidental PII from exception details
		assertEquals(1, logAppender.list.size());
		String errorLog = logAppender.list.getFirst().getFormattedMessage();
		assertTrue(errorLog.contains("VAULT_CRYPTO_FAILURE"));
		assertTrue(errorLog.contains("retryId="));
		assertFalse(errorLog.contains("Hồ Văn Tiết"));
		assertFalse(errorLog.contains("Ho Van Tiet"));
		assertFalse(errorLog.contains("tiet.ho@student.wisefi.vn"));
		assertFalse(errorLog.contains("104277"));
	}

	@Test
	void ac3_blocksSubmissionWhenStudentIdentityIsMissing() {
		var invalidSubmission = new GradingSubmissionInput(
				9010L,
				510L,
				null,
				"   ",
				"",
				"general",
				Map.of("q1", "Some text")
		);

		var dispatch = gateway.submitToAiQueue(invalidSubmission);

		assertFalse(dispatch.queued());
		assertTrue(dispatch.retryScheduled());
		assertEquals("MISSING_STUDENT_IDENTITY", dispatch.reasonCode());
		verifyNoInteractions(queuePort);
	}
}
