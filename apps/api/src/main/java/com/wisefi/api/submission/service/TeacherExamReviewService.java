package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.attempt.repository.AttemptResultRepository;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.exam.dto.ExamLayout;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.dto.AutomaticResult;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.notification.service.NotificationService;
import com.wisefi.api.submission.dto.response.TeacherExamReviewResponse;
import com.wisefi.api.submission.dto.response.TeacherExamReviewResponse.Answer;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class TeacherExamReviewService {
	private final TeacherSubmissionRepository submissions;
	private final AttemptRepository attempts;
	private final AttemptResultRepository results;
	private final AssignmentRepository assignments;
	private final ExamVersionRepository versions;
	private final WritingDraftRepository drafts;
	private final AutomaticResultView automaticResults;
	private final ObjectMapper mapper;
	private final NotificationService notifications;
	private com.wisefi.api.submission.repository.ReviewWorkspaceRepository workspaces;
	@org.springframework.beans.factory.annotation.Autowired
	void setWorkspaces(com.wisefi.api.submission.repository.ReviewWorkspaceRepository workspaces) { this.workspaces = workspaces; }

	public TeacherExamReviewService(TeacherSubmissionRepository submissions, AttemptRepository attempts,
			AttemptResultRepository results, AssignmentRepository assignments, ExamVersionRepository versions,
			WritingDraftRepository drafts, AutomaticResultView automaticResults, ObjectMapper mapper) {
		this(submissions, attempts, results, assignments, versions, drafts, automaticResults, mapper, null);
	}

	@Autowired
	public TeacherExamReviewService(TeacherSubmissionRepository submissions, AttemptRepository attempts,
			AttemptResultRepository results, AssignmentRepository assignments, ExamVersionRepository versions,
			WritingDraftRepository drafts, AutomaticResultView automaticResults, ObjectMapper mapper,
			NotificationService notifications) {
		this.submissions = submissions;
		this.attempts = attempts;
		this.results = results;
		this.assignments = assignments;
		this.versions = versions;
		this.drafts = drafts;
		this.automaticResults = automaticResults;
		this.mapper = mapper;
		this.notifications = notifications;
	}

	@Transactional(readOnly = true)
	public TeacherExamReviewResponse getReview(long teacherId, long classId, long assignmentId, long attemptId) {
		requireAssignment(teacherId, classId, assignmentId);
		var attempt = requireSubmittedAttempt(assignmentId, attemptId);
		var result = results.findById(attemptId).orElse(null);
		AutomaticResult automatic = result == null ? null : automaticResults.read(result);
		var assignment = assignments.findById(assignmentId).orElseThrow();
		var version = versions.findById(assignment.getExamVersionId()).orElseThrow();
		var answers = mapper.readTree(attempt.getAnswers());
		var key = mapper.readTree(version.getAnswerKey());
		var items = new ArrayList<Answer>();
		for (JsonNode question : mapper.readTree(version.getQuestions())) {
			String id = question.path("id").asString();
			String answer = answers.path(id).asString("");
			String expected = "ESSAY".equals(question.path("type").asString()) ? "" : key.path(id).asString("");
			var options = question.path("options");
			var item = automatic == null ? null : automatic.details().items().get(id);
			items.add(new Answer(question.path("prompt").asString(), options.path(answer).asString(answer),
					options.path(expected).asString(expected), item == null ? null : item.status()));
		}
		if (items.isEmpty()) {
			String writing = answers.path("__writing").asString("");
			items.add(new Answer(version.getInstructions(), writing, "", writing.isBlank() ? "blank" : "review"));
		}
		BigDecimal draftScore = result == null ? null : result.getAiDraftScore();
		var criteria = version.getExamLayout() == null ? List.<String>of()
				: mapper.readValue(version.getExamLayout(), ExamLayout.class).writingCriteriaOrEmpty();
		return new TeacherExamReviewResponse(result == null ? "ai_processing" : result.getReviewStatus(),
				draftScore == null ? null : draftScore.setScale(1, RoundingMode.HALF_UP),
				result == null ? null : result.getTeacherScore(), automatic, items, criteria);
	}

	@Transactional
	public void approve(long teacherId, long classId, long assignmentId, long attemptId, BigDecimal score) {
		requireExam(teacherId, classId, assignmentId);
		requireSubmittedAttempt(assignmentId, attemptId);
		var result = results.findByIdWithLock(attemptId)
				.orElseThrow(() -> conflict("This submission has not been graded."));
		if (!"ready".equals(result.getGradingStatus()) || "sent".equals(result.getReviewStatus())) {
			throw conflict("This submission cannot be approved in its current state.");
		}
		if (workspaces != null && workspaces.exists(attemptId)) throw conflict("Use the review workspace to approve this submission.");
		if (workspaces != null) workspaces.auditLegacyScore(attemptId,teacherId,result.getTeacherScore(),score);
		result.approve(score, Instant.now());
	}

	private ReviewWorkspaceService reviewWorkspaces;
	@org.springframework.beans.factory.annotation.Autowired
	void setReviewWorkspaces(ReviewWorkspaceService service) { this.reviewWorkspaces = service; }

	@Transactional
	public ReleaseResult release(long teacherId, long classId, long assignmentId, long attemptId) {
		requireExam(teacherId, classId, assignmentId);
		requireSubmittedAttempt(assignmentId, attemptId);
		var result = results.findByIdWithLock(attemptId).orElseThrow(() -> conflict("Grading result is missing."));
		if ("sent".equals(result.getReviewStatus())) return new ReleaseResult(true, "sent", null, null);
		var verification = reviewWorkspaces.verifyForRelease(teacherId, classId, assignmentId, attemptId);
		if (!verification.verified()) return new ReleaseResult(false, result.getReviewStatus(), verification.firstIncompleteId(), verification.message());
		var workspace = reviewWorkspaces.get(teacherId, classId, assignmentId, attemptId);
		result.release(Instant.now());
		result.correctPublishedScore(workspace.totalScore(), Instant.now());
		if (notifications != null) notifications.notifyResultsReadyForAttempts(assignmentId, List.of(attemptId));
		return new ReleaseResult(true, "sent", null, null);
	}

	@Transactional
	public BatchReleaseResult releaseApproved(long teacherId, long classId, long assignmentId) {
		requireExam(teacherId, classId, assignmentId);
		int releasedCount=0;
		int skippedCount=0;
		var newlyReleased=new ArrayList<Long>();
		for(long attemptId:attempts.findSubmittedAttemptIdsByAssignmentId(assignmentId)) {
			var result=results.findByIdWithLock(attemptId).orElse(null);
			if(result==null) { skippedCount++; continue; }
			if("sent".equals(result.getReviewStatus())) continue;
			if(!"ready".equals(result.getGradingStatus()) || reviewWorkspaces==null) { skippedCount++; continue; }
			var verification=reviewWorkspaces.verifyForRelease(teacherId,classId,assignmentId,attemptId);
			if(!verification.verified()) { if("approved".equals(result.getReviewStatus())) result.resetTeacherReview(); skippedCount++; continue; }
			var workspace=reviewWorkspaces.get(teacherId,classId,assignmentId,attemptId);
			result.release(Instant.now());
			result.correctPublishedScore(workspace.totalScore(),Instant.now());
			releasedCount++;
			newlyReleased.add(attemptId);
		}
		if(releasedCount>0 && notifications!=null) notifications.notifyResultsReadyForAttempts(assignmentId,newlyReleased);
		return new BatchReleaseResult(releasedCount,skippedCount);
	}
	public record ReleaseResult(boolean released,String reviewStatus,String firstIncompleteId,String message) {}
	public record BatchReleaseResult(int releasedCount,int skippedCount) {}
	private void requireExam(long teacherId, long classId, long assignmentId) {
		var assignment = requireAssignment(teacherId, classId, assignmentId);
		if (!"exam".equals(assignment.mode())) {
			throw conflict("Practice results are published automatically.");
		}
	}

	private TeacherSubmissionRepository.AssignmentHeaderRow requireAssignment(long teacherId, long classId,
			long assignmentId) {
		if (!submissions.ownsAssignment(teacherId, classId, assignmentId)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found.");
		}
		return submissions.findAssignmentForTeacher(teacherId, classId, assignmentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found."));
	}

	private AttemptEntity requireSubmittedAttempt(long assignmentId, long attemptId) {
		return attempts.findById(attemptId)
				.filter(attempt -> attempt.getAssignmentId() == assignmentId && attempt.isFinalized())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found."));
	}

	private static ResponseStatusException conflict(String message) {
		return new ResponseStatusException(HttpStatus.CONFLICT, message);
	}
}
