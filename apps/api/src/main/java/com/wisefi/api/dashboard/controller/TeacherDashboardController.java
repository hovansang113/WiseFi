package com.wisefi.api.dashboard.controller;

import com.wisefi.api.dashboard.dto.response.ClassDetailResponse;
import com.wisefi.api.dashboard.dto.response.InviteQrResponse;
import com.wisefi.api.dashboard.dto.response.TeacherDashboardResponse;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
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
@RequestMapping("/api/teacher")
public class TeacherDashboardController {
	private final TeacherDashboardService dashboardService;

	public TeacherDashboardController(TeacherDashboardService dashboardService) {
		this.dashboardService = dashboardService;
	}

	@GetMapping("/dashboard")
	public TeacherDashboardResponse getDashboard(@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		return dashboardService.getDashboard(teacherId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher account not found."));
	}

	@GetMapping("/classes/{classId}")
	public ResponseEntity<ClassDetailResponse> getClassDetail(@PathVariable long classId, @AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var detail = dashboardService.getClassDetail(teacherId, classId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detail);
	}

	@GetMapping("/classes/{classId}/invite-qr")
	public ResponseEntity<InviteQrResponse> getClassInviteQr(@PathVariable long classId, @AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var qr = dashboardService.getClassInviteQr(teacherId, classId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(qr);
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
