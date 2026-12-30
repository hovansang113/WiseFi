package com.wisefi.api.submission.controller;

import java.util.List;
import java.util.Map;

import com.wisefi.api.submission.dto.request.ApproveExamResultRequest;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse;
import com.wisefi.api.submission.dto.response.TeacherExamReviewResponse;
import com.wisefi.api.submission.dto.response.TeacherSubmissionResultResponse;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse;
import com.wisefi.api.submission.service.TeacherSubmissionService;
import com.wisefi.api.submission.service.TeacherExamReviewService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/teacher/classes")
public class TeacherSubmissionController {
	private final TeacherSubmissionService submissionService;
	private final TeacherExamReviewService examReviews;

	public TeacherSubmissionController(TeacherSubmissionService submissionService, TeacherExamReviewService examReviews) {
		this.submissionService = submissionService;
		this.examReviews = examReviews;
	}

	@GetMapping("/{classId}/submissions/overview")
	public ResponseEntity<TeacherSubmissionsOverviewResponse> getClassOverview(
			@PathVariable long classId,
			@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var overview = submissionService.getClassOverview(teacherId, classId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(overview);
	}

	@GetMapping("/{classId}/assignments/{assignmentId}/submissions")
	public ResponseEntity<AssignmentSubmissionsResponse> getAssignmentSubmissions(
			@PathVariable long classId,
			@PathVariable long assignmentId,
			@RequestParam(name = "status", defaultValue = TeacherSubmissionService.STATUS_ALL) String status,
			@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var response = submissionService.getAssignmentSubmissions(teacherId, classId, assignmentId, status)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
	}

	@GetMapping("/{classId}/assignments/{assignmentId}/results")
	public ResponseEntity<List<TeacherSubmissionResultResponse>> getResults(
			@PathVariable long classId,
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var results = submissionService.getResults(teacherId, classId, assignmentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(results);
	}

	@GetMapping("/{classId}/assignments/{assignmentId}/submissions/{attemptId}")
	public ResponseEntity<TeacherExamReviewResponse> getReview(@PathVariable long classId,
			@PathVariable long assignmentId, @PathVariable long attemptId, @AuthenticationPrincipal Jwt jwt) {
		var review = examReviews.getReview(requireTeacherId(jwt), classId, assignmentId, attemptId);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(review);
	}

	@PutMapping("/{classId}/assignments/{assignmentId}/submissions/{attemptId}/approval")
	public Map<String, String> approve(@PathVariable long classId, @PathVariable long assignmentId,
			@PathVariable long attemptId, @AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ApproveExamResultRequest request) {
		examReviews.approve(requireTeacherId(jwt), classId, assignmentId, attemptId, request.score());
		return Map.of("reviewStatus", "approved");
	}

	@PostMapping("/{classId}/assignments/{assignmentId}/submissions/{attemptId}/release")
	public ResponseEntity<TeacherExamReviewService.ReleaseResult> release(@PathVariable long classId, @PathVariable long assignmentId,
			@PathVariable long attemptId, @AuthenticationPrincipal Jwt jwt) {
		var result = examReviews.release(requireTeacherId(jwt), classId, assignmentId, attemptId);
		return ResponseEntity.status(result.released() ? HttpStatus.OK : HttpStatus.CONFLICT).body(result);
	}

	@PostMapping("/{classId}/assignments/{assignmentId}/submissions/release")
	public Map<String, Integer> releaseApproved(@PathVariable long classId, @PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		var result = examReviews.releaseApproved(requireTeacherId(jwt), classId, assignmentId);
		return Map.of("releasedCount", result.releasedCount(), "skippedCount", result.skippedCount());
	}

	private static long requireTeacherId(Jwt jwt) {
		if (jwt == null || !"teacher".equals(jwt.getClaimAsString("role"))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher access is required.");
		}
		String subject = jwt.getSubject();
		if (subject == null || subject.isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher access is required.");
		}
		try {
			return Long.parseLong(subject);
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher access is required.", exception);
		}
	}
}
