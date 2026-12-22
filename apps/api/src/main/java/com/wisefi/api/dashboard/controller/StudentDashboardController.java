package com.wisefi.api.dashboard.controller;

import com.wisefi.api.dashboard.dto.response.StudentClassDetailResponse;
import com.wisefi.api.dashboard.dto.response.StudentDashboardResponse;
import com.wisefi.api.dashboard.service.StudentDashboardService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student")
public class StudentDashboardController {
	private final StudentDashboardService dashboardService;

	public StudentDashboardController(StudentDashboardService dashboardService) {
		this.dashboardService = dashboardService;
	}

	@GetMapping("/dashboard")
	public StudentDashboardResponse getDashboard(@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return dashboardService.getDashboard(studentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found."));
	}

	@GetMapping("/classes/{classId}")
	public StudentClassDetailResponse getClassDetail(@PathVariable long classId, @AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return dashboardService.getClassDetail(studentId, classId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found."));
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
