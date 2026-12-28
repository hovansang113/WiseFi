package com.wisefi.api.progress.controller;

import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse;
import com.wisefi.api.progress.service.TeacherProgressService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/teacher/classes")
public class TeacherProgressController {
	private final TeacherProgressService progressService;

	public TeacherProgressController(TeacherProgressService progressService) {
		this.progressService = progressService;
	}

	@GetMapping("/{classId}/progress")
	public ResponseEntity<TeacherClassProgressResponse> getClassProgress(
			@PathVariable long classId,
			@RequestParam(name = "assignmentId", required = false) Long assignmentId,
			@RequestParam(name = "filter", defaultValue = TeacherProgressService.FILTER_ALL) String filter,
			@RequestParam(name = "sort", defaultValue = TeacherProgressService.SORT_DEFAULT) String sort,
			@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var response = progressService.getClassProgress(teacherId, classId, assignmentId, filter, sort)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom or assignment not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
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
