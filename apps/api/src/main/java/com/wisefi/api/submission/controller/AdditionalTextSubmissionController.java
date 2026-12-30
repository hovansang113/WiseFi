package com.wisefi.api.submission.controller;

import java.util.List;

import com.wisefi.api.submission.dto.response.AdditionalTextSubmissionResponse;
import com.wisefi.api.submission.dto.response.AdditionalTextSubmissionResponse.Student;
import com.wisefi.api.submission.service.AdditionalTextSubmissionService;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/teacher/classes/{classId}/assignments/{assignmentId}/additional-submissions")
public class AdditionalTextSubmissionController {
	private final AdditionalTextSubmissionService service;

	public AdditionalTextSubmissionController(AdditionalTextSubmissionService service) { this.service = service; }

	@org.springframework.web.bind.annotation.GetMapping("/students")
	public List<Student> roster(@PathVariable long classId, @PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		return service.roster(teacherId(jwt), classId, assignmentId);
	}

	@PostMapping(path = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public AdditionalTextSubmissionResponse validate(@PathVariable long classId, @PathVariable long assignmentId,
			@RequestParam("files") List<MultipartFile> files, @RequestParam(required = false) List<Long> studentIds,
			@AuthenticationPrincipal Jwt jwt) {
		return service.validate(teacherId(jwt), classId, assignmentId, files, studentIds);
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public AdditionalTextSubmissionResponse save(@PathVariable long classId, @PathVariable long assignmentId,
			@RequestParam("files") List<MultipartFile> files, @RequestParam(required = false) List<Long> studentIds,
			@AuthenticationPrincipal Jwt jwt) {
		return service.save(teacherId(jwt), classId, assignmentId, files, studentIds);
	}

	private static long teacherId(Jwt jwt) {
		if (jwt == null || !"teacher".equals(jwt.getClaimAsString("role"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		try { return Long.parseLong(jwt.getSubject()); }
		catch (RuntimeException invalid) { throw new ResponseStatusException(HttpStatus.FORBIDDEN); }
	}
}
