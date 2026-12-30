package com.wisefi.api.submission.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.attempt.repository.AttemptResultRepository;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TeacherExamReviewServiceTests {
    @Test
    void singleReleaseBlocksWithFirstIncompleteItemAndLeavesStatusPending() {
        var context = context(List.of(501L));
        var pending = readyResult(501);
        when(context.results().findByIdWithLock(501)).thenReturn(Optional.of(pending));
        when(context.workspaces().verifyForRelease(10, 101, 901, 501))
                .thenReturn(new ReviewWorkspaceService.Verification(false, "criterion:writing", "Writing — confirm this component score before release."));

        var response = context.service().release(10, 101, 901, 501);

        assertFalse(response.released());
        assertEquals("criterion:writing", response.firstIncompleteId());
        assertEquals("pending_review", pending.getReviewStatus());
    }

    @Test
    void batchReleasePublishesOnlyVerifiedSyntheticSubmissionAndCountsSkippedOnes() {
        var context = context(List.of(501L, 502L, 503L, 504L, 505L));
        var verified = readyResult(501);
        var incomplete = readyResult(502);
        var processing = new AttemptResultEntity(503);
        var released = readyResult(504);
        released.release(Instant.now());
        when(context.results().findByIdWithLock(501)).thenReturn(Optional.of(verified));
        when(context.results().findByIdWithLock(502)).thenReturn(Optional.of(incomplete));
        when(context.results().findByIdWithLock(503)).thenReturn(Optional.of(processing));
        when(context.results().findByIdWithLock(504)).thenReturn(Optional.of(released));
        when(context.workspaces().verifyForRelease(10, 101, 901, 501)).thenReturn(new ReviewWorkspaceService.Verification(true, null, null));
        when(context.workspaces().verifyForRelease(10, 101, 901, 502)).thenReturn(new ReviewWorkspaceService.Verification(false, "feedback-empty", "Confirm empty feedback."));
        when(context.workspaces().get(10, 101, 901, 501)).thenReturn(VerifiedReleaseFixtures.verifiedWithProctorAlert());

        var result = context.service().releaseApproved(10, 101, 901);

        assertEquals(1, result.releasedCount());
        assertEquals(3, result.skippedCount());
        assertEquals("sent", verified.getReviewStatus());
        assertEquals("pending_review", incomplete.getReviewStatus());
        assertEquals("ai_processing", processing.getReviewStatus());
        assertEquals("sent", released.getReviewStatus());
    }

    private static AttemptResultEntity readyResult(long attemptId) {
        var result = new AttemptResultEntity(attemptId, BigDecimal.ZERO, 0, 0, 0, "{}", Instant.now(), false);
        result.prepareForReview(new BigDecimal("8"));
        return result;
    }

    private static Context context(List<Long> ids) {
        var submissions = mock(TeacherSubmissionRepository.class);
        var attempts = mock(AttemptRepository.class);
        var results = mock(AttemptResultRepository.class);
        var assignments = mock(AssignmentRepository.class);
        var versions = mock(ExamVersionRepository.class);
        when(submissions.ownsAssignment(10, 101, 901)).thenReturn(true);
        when(submissions.findAssignmentForTeacher(10, 101, 901)).thenReturn(Optional.of(
                new TeacherSubmissionRepository.AssignmentHeaderRow(901, "Synthetic exam", "exam", 1800, Instant.now())));
        when(attempts.findSubmittedAttemptIdsByAssignmentId(901)).thenReturn(ids);
        for (long id : ids) {
            var attempt = mock(AttemptEntity.class);
            when(attempt.getAssignmentId()).thenReturn(901L);
            when(attempt.isFinalized()).thenReturn(true);
            when(attempts.findById(id)).thenReturn(Optional.of(attempt));
        }
        var workspaceService = mock(ReviewWorkspaceService.class);
        var service = new TeacherExamReviewService(submissions, attempts, results, assignments, versions,
                mock(WritingDraftRepository.class), mock(AutomaticResultView.class), JsonMapper.builder().build(), null);
        service.setReviewWorkspaces(workspaceService);
        return new Context(service, results, workspaceService);
    }

    private record Context(TeacherExamReviewService service, AttemptResultRepository results, ReviewWorkspaceService workspaces) {}
}
