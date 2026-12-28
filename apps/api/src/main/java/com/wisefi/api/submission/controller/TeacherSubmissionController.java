package com.wisefi.api.submission.controller;

import java.util.List;

import com.wisefi.api.submission.dto.response.TeacherSubmissionResultResponse;
import com.wisefi.api.submission.service.TeacherSubmissionService;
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
@RequestMapping("/api/teacher/classes/{classId}/assignments/{assignmentId}/submissions")
public class TeacherSubmissionController {
	private final TeacherSubmissionService submissions;

	public TeacherSubmissionController(TeacherSubmissionService submissions) {
		this.submissions = submissions;
	}

	@GetMapping
	public ResponseEntity<List<TeacherSubmissionResultResponse>> getResults(@PathVariable long classId,
			@PathVariable long assignmentId, @AuthenticationPrincipal Jwt jwt) {
		long teacherId = Long.parseLong(jwt.getSubject());
		var results = submissions.getResults(teacherId, classId, assignmentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(results);
	}
}
