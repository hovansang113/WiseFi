package com.wisefi.api.attempt.service;

import java.time.Instant;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.grading.service.AutomaticGradingService;
import com.wisefi.api.writing.entity.WritingDraftEntity;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttemptFinalizationSnapshotTests {

	@Test
	void snapshotsServerWritingAndPreservesQuestionAnswersAtTimeout() {
		var attempts = mock(AttemptRepository.class);
		var grading = mock(AutomaticGradingService.class);
		var drafts = mock(WritingDraftRepository.class);
		var mapper = new ObjectMapper();
		var service = new AttemptFinalizationService(attempts, grading, mock(TransactionTemplate.class), drafts, mapper);
		var cutoff = Instant.parse("2026-12-28T03:00:00Z");
		var attempt = AttemptEntity.start(5, 6, 7, cutoff.minusSeconds(60), cutoff, 60);
		attempt.saveProgress("{\"q1\":\"A\"}", 10);
		when(drafts.findByStudentIdAndAssignmentId(7, 5))
				.thenReturn(Optional.of(new WritingDraftEntity(7, 5, "Original sentence.", 2)));

		service.finalizeLockedAttempt(attempt, "timed_out", cutoff, 0);

		var answers = mapper.readTree(attempt.getAnswers());
		assertEquals("A", answers.path("q1").asString());
		assertEquals("Original sentence.", answers.path("__writing").asString());
		assertEquals(cutoff, attempt.getSubmittedAt());
		assertEquals("timed_out", attempt.getStatus());
		verify(attempts).saveAndFlush(attempt);
		verify(grading).gradeFinalizedAttempt(attempt);
	}

	@Test
	void repeatedFinalizationCannotReplaceSubmittedOriginal() {
		var drafts = mock(WritingDraftRepository.class);
		var mapper = new ObjectMapper();
		var service = new AttemptFinalizationService(mock(AttemptRepository.class), mock(AutomaticGradingService.class),
				mock(TransactionTemplate.class), drafts, mapper);
		var now = Instant.parse("2026-12-28T03:00:00Z");
		var attempt = AttemptEntity.start(5, 6, 7, now.minusSeconds(60), 60);
		attempt.saveProgress("{\"__writing\":\"Submitted original.\"}", 0);
		attempt.finalizeAttempt("submitted", now, 0);

		service.finalizeLockedAttempt(attempt, "timed_out", now.plusSeconds(60), 0);

		assertEquals("Submitted original.", mapper.readTree(attempt.getAnswers()).path("__writing").asString());
		assertEquals(now, attempt.getSubmittedAt());
		assertEquals("submitted", attempt.getStatus());
		verifyNoInteractions(drafts);
	}
}
