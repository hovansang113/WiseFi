package com.wisefi.api.submission.controller;

import com.wisefi.api.submission.dto.response.StudentSubmissionStatusResponse;
import com.wisefi.api.submission.service.StudentSubmissionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student/assignments")
public class StudentSubmissionController {
	private final StudentSubmissionService submissionService;

	public StudentSubmissionController(StudentSubmissionService submissionService) {
		this.submissionService = submissionService;
	}

	@GetMapping("/{assignmentId}/submission")
	public StudentSubmissionStatusResponse getSubmissionStatus(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return submissionService.getSubmissionStatus(studentId, assignmentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment submission not found."));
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
