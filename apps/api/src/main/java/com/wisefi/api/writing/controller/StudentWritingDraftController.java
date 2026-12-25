package com.wisefi.api.writing.controller;

import com.wisefi.api.writing.dto.request.PauseAttemptRequest;
import com.wisefi.api.writing.dto.request.SaveWritingDraftRequest;
import com.wisefi.api.writing.dto.request.SubmitAttemptRequest;
import com.wisefi.api.writing.dto.response.WritingDraftResponse;
import com.wisefi.api.writing.service.WritingDraftService;
import com.wisefi.api.writing.service.WritingDraftService.DraftErrorCode;
import com.wisefi.api.writing.service.WritingDraftService.WritingDraftException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student/assignments/{assignmentId}")
public class StudentWritingDraftController {
	private final WritingDraftService writingDraftService;

	public StudentWritingDraftController(WritingDraftService writingDraftService) {
		this.writingDraftService = writingDraftService;
	}

	@GetMapping("/draft")
	public WritingDraftResponse getDraft(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return writingDraftService.getDraft(studentId, assignmentId);
	}

	@PutMapping("/draft")
	public WritingDraftResponse saveDraft(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody SaveWritingDraftRequest request) {
		long studentId = requireStudentId(jwt);
		return writingDraftService.saveDraft(studentId, assignmentId, request);
	}

	@PostMapping("/attempt/start")
	public WritingDraftResponse startOrResumeAttempt(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return writingDraftService.startOrResumeAttempt(studentId, assignmentId);
	}

	@PostMapping("/attempt/pause")
	public WritingDraftResponse pauseAttempt(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody(required = false) PauseAttemptRequest request) {
		long studentId = requireStudentId(jwt);
		return writingDraftService.pauseAttempt(studentId, assignmentId, request);
	}

	@PostMapping("/attempt/submit")
	public WritingDraftResponse submitAttempt(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody(required = false) SubmitAttemptRequest request) {
		long studentId = requireStudentId(jwt);
		return writingDraftService.submitAttempt(studentId, assignmentId, request);
	}

	@ExceptionHandler(WritingDraftException.class)
	ResponseEntity<ProblemDetail> handleWritingDraftException(WritingDraftException exception) {
		HttpStatus status = mapStatus(exception.errorCode());
		ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, exception.getMessage());
		detail.setProperty("errorCode", exception.errorCode().name());
		return ResponseEntity.status(status).body(detail);
	}

	private static HttpStatus mapStatus(DraftErrorCode errorCode) {
		return switch (errorCode) {
			case INVALID_ASSIGNMENT, VALIDATION_FAILED -> HttpStatus.BAD_REQUEST;
			case STUDENT_NOT_ACTIVE, ASSIGNMENT_FORBIDDEN -> HttpStatus.FORBIDDEN;
			case SUBMISSION_FINALIZED, VERSION_CONFLICT -> HttpStatus.CONFLICT;
		};
	}

	private static long requireStudentId(Jwt jwt) {
		if (jwt == null || !"student".equals(jwt.getClaimAsString("role"))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student access is required.");
		}
		String subject = jwt.getSubject();
		if (subject == null || subject.isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student access is required.");
		}
		try {
			return Long.parseLong(subject);
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student access is required.", exception);
		}
	}
}
