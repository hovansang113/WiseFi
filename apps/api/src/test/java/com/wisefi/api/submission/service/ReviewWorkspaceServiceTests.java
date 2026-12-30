package com.wisefi.api.submission.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import com.wisefi.api.attempt.entity.*;
import com.wisefi.api.attempt.repository.*;
import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.exam.entity.ExamVersionEntity;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.submission.dto.response.ReviewWorkspace;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.*;
import com.wisefi.api.submission.dto.request.SaveReviewWorkspaceRequest;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class ReviewWorkspaceServiceTests {
    private ReviewWorkspaceService service;
    private TeacherSubmissionRepository submissions;
    private AttemptResultEntity result;
    private JdbcTemplate jdbc;
    private ReviewWorkspace workspace;
    @BeforeEach
    void setup() {
        submissions=mock(TeacherSubmissionRepository.class);
        var attempts=mock(AttemptRepository.class); var results=mock(AttemptResultRepository.class);
        jdbc=mock(JdbcTemplate.class); var attempt=mock(AttemptEntity.class);
        var assignments=mock(AssignmentRepository.class); var assignment=mock(AssignmentEntity.class);
        var versions=mock(ExamVersionRepository.class); var exam=mock(ExamVersionEntity.class);
        when(submissions.ownsAssignment(1,2,3)).thenReturn(true);
        when(attempt.getAssignmentId()).thenReturn(3L);when(attempt.isFinalized()).thenReturn(true);
        when(assignment.getExamVersionId()).thenReturn(30L);
        when(assignments.findById(3L)).thenReturn(Optional.of(assignment));
        when(versions.findById(30L)).thenReturn(Optional.of(exam));
        when(exam.getQuestions()).thenReturn("[{\"id\":\"q1\",\"type\":\"ESSAY\",\"prompt\":\"Prompt\",\"topic\":\"Writing\"}]");
        when(exam.getExamLayout()).thenReturn(null);
        when(attempts.findById(4L)).thenReturn(Optional.of(attempt));
        result=new AttemptResultEntity(4,BigDecimal.ZERO,0,0,0,"{}",Instant.now(),false);result.prepareForReview(null);
        when(results.findById(4L)).thenReturn(Optional.of(result));when(results.findByIdWithLock(4L)).thenReturn(Optional.of(result));
        workspace=new ReviewWorkspace(1,"pending_review","Student",Instant.now(),"Exam","exam",0,
            List.of(new Answer("q1","Prompt","Hello.",List.of(new Sentence("q1:1",1,"Hello.")))),
            List.of(new Component("q1:criterion:0","Content",BigDecimal.TEN,null,null,true)),
            List.of(),List.of(),null,null,List.of());
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<ReviewWorkspace>>any(),eq(4L)))
            .thenAnswer(invocation->List.of(workspace));
        service=new ReviewWorkspaceService(submissions,attempts,results,assignments,versions,mock(UserRepository.class),mock(AutomaticResultView.class),jdbc,JsonMapper.builder().findAndAddModules().build());
    }
    private SaveReviewWorkspaceRequest request(long version,BigDecimal score,List<Comment> comments,boolean reviewed) {
        return new SaveReviewWorkspaceRequest(version,Map.of("q1:criterion:0",score),comments,List.of(),reviewed,Set.of("q1:criterion:0"),true);
    }
    @Test void rejectsOtherTeachersBeforeReadingContent() {
        assertThrows(ResponseStatusException.class,()->service.get(8,2,3,4));
        verifyNoInteractions(jdbc);
    }
    @Test void rejectsStaleRevisionAndInvalidRanges() {
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(1,2,3,4,request(0,BigDecimal.ONE,List.of(),false))).getStatusCode().value());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.save(1,2,3,4,request(1,new BigDecimal("10.001"),List.of(),false))).getStatusCode().value());
    }
    @Test void rejectsCommentAnchorFromAnotherSubmission() {
        assertThrows(ResponseStatusException.class,()->service.save(1,2,3,4,request(1,BigDecimal.ONE,List.of(new Comment("c1","other:1","Text")),false)));
    }
    @Test void manualReviewPersistsScoreCommentAndAuditAndDoesNotPublish() {
        var saved=service.save(1,2,3,4,request(1,new BigDecimal("8.5"),List.of(new Comment("c1","q1:1","Good sentence")),true));
        assertEquals("approved",saved.reviewStatus());assertEquals("approved",result.getReviewStatus());
        assertEquals(new BigDecimal("8.500"),saved.totalScore());assertEquals(2,saved.version());assertNull(result.getReleasedAt());
        verify(jdbc,times(5)).update(startsWith("insert into submission_review_audit"),any(Object[].class));
    }
    @Test void sentSubmissionCannotBeChanged() {
        result.release(Instant.now());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(1,2,3,4,request(1,BigDecimal.ONE,List.of(),false))).getStatusCode().value());
    }
    @Test void sentenceAnchorsAreDeterministicAndPreserveText() {
        String original="A first sentence. A second sentence!";
        var sentences=ReviewWorkspaceService.sentences("q",original);
        assertEquals(List.of("q:1","q:2"),sentences.stream().map(Sentence::id).toList());
        assertEquals(original,String.join("",sentences.stream().map(Sentence::text).toList()));
    }

    @Test void syntheticFixturesBlockFirstUnconfirmedComponentAndPendingFeedback() {
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<ReviewWorkspace>>any(),eq(4L)))
            .thenReturn(List.of(VerifiedReleaseFixtures.unconfirmedScore()))
            .thenReturn(List.of(VerifiedReleaseFixtures.pendingFeedback()));
        var missingScore=service.verifyForRelease(1,2,3,4);
        assertFalse(missingScore.verified());
        assertEquals("q1:criterion:0",missingScore.firstIncompleteId());
        var feedback=service.verifyForRelease(1,2,3,4);
        assertFalse(feedback.verified());
        assertEquals("suggestion:ai-1",feedback.firstIncompleteId());
    }

    @Test void syntheticFixtureAllowsReleaseDespiteProctoringAlertsWhenVerified() {
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<ReviewWorkspace>>any(),eq(4L)))
            .thenReturn(List.of(VerifiedReleaseFixtures.verifiedWithProctorAlert()));
        var result=service.verifyForRelease(1,2,3,4);
        assertTrue(result.verified());
        assertNull(result.firstIncompleteId());
    }

    @Test void syntheticEmptyFeedbackFixtureRequiresExplicitConfirmation() {
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<ReviewWorkspace>>any(),eq(4L)))
            .thenReturn(List.of(VerifiedReleaseFixtures.emptyFeedbackUnconfirmed()));
        var result=service.verifyForRelease(1,2,3,4);
        assertFalse(result.verified());
        assertEquals("feedback-empty",result.firstIncompleteId());
    }

    @Test void correctionAfterReleaseKeepsSentStatusAndUpdatesScore() {
        result.release(Instant.now());
        var correction = new SaveReviewWorkspaceRequest(1, Map.of("q1:criterion:0", new BigDecimal("8.5")),
                List.of(), List.of(), false, Set.of("q1:criterion:0"), true, "Corrected the score after review.");
        var corrected=service.correctAfterRelease(1,2,3,4,correction);
        assertEquals("sent",corrected.reviewStatus());
        assertEquals("sent",result.getReviewStatus());
        assertEquals(new BigDecimal("8.500"),result.getTeacherScore());
        assertNotNull(result.getReleasedAt());
    }

    @Test void correctionCannotClearPublishedScoreWithMissingComponentValue() {
        result.approve(new BigDecimal("8.5"),Instant.now());
        result.release(Instant.now());
        var body=new SaveReviewWorkspaceRequest(1,Collections.singletonMap("q1:criterion:0",null),List.of(),List.of(),false,Set.of("q1:criterion:0"),true);
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.correctAfterRelease(1,2,3,4,body)).getStatusCode().value());
        assertEquals(new BigDecimal("8.5"),result.getTeacherScore());
        assertEquals("sent",result.getReviewStatus());
    }
}
