package com.wisefi.api.submission.controller;

import com.wisefi.api.submission.dto.response.StudentSubmissionStatusResponse;
import com.wisefi.api.submission.dto.response.StudentWeakTopicsResponse;
import com.wisefi.api.submission.service.StudentSubmissionService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student")
public class StudentSubmissionController {
	private final StudentSubmissionService submissionService;

	public StudentSubmissionController(StudentSubmissionService submissionService) {
		this.submissionService = submissionService;
	}

	@GetMapping("/assignments/{assignmentId}/submission")
	public ResponseEntity<StudentSubmissionStatusResponse> getSubmissionStatus(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		var result = submissionService.getSubmissionStatus(studentId, assignmentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment submission not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
	}

	@GetMapping("/weak-topics")
	public ResponseEntity<StudentWeakTopicsResponse> getWeakTopics(@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(submissionService.getWeakTopics(studentId));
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
