package com.wisefi.api.proctor.controller;

import java.time.Instant;
import java.util.List;

import com.wisefi.api.proctor.dto.ProctorEvidenceAccessResponse;
import com.wisefi.api.proctor.dto.TeacherProctorEvidenceMetadata;
import com.wisefi.api.proctor.dto.ProctorTimelineItem;
import com.wisefi.api.proctor.dto.TeacherProctorStudentStatus;
import com.wisefi.api.proctor.dto.TeacherProctorEventSummary;
import com.wisefi.api.proctor.service.TeacherProctorReviewService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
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
	@RequestMapping("/api/teacher/assignments/{assignmentId}")
public class TeacherProctorReviewController {
	private final TeacherProctorReviewService service;

	public TeacherProctorReviewController(TeacherProctorReviewService service) {
		this.service = service;
	}

	@GetMapping("/proctor-events")
	public ResponseEntity<Page<ProctorTimelineItem>> getTimeline(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
			@RequestParam(defaultValue = "25") @Min(1) @Max(100) int size,
			@RequestParam(required = false) @Size(max = 32) String eventType,
			@RequestParam(required = false) @Min(1) Long studentId,
			@RequestParam(defaultValue = "false") boolean hasEvidence,
			@RequestParam(required = false) Instant from,
			@RequestParam(required = false) Instant to) {
		var result = service.getTimeline(requireTeacherId(jwt), assignmentId, page, size, eventType, studentId, hasEvidence, from, to);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
	}

	@GetMapping("/proctoring/summary")
	public ResponseEntity<TeacherProctorEventSummary> getEventSummary(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) @Min(1) Long studentId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(service.getEventSummary(requireTeacherId(jwt), assignmentId, studentId));
	}

	@GetMapping("/proctoring/students")
	public ResponseEntity<List<TeacherProctorStudentStatus>> getStudentStatuses(
			@PathVariable long assignmentId, @AuthenticationPrincipal Jwt jwt) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(service.getStudentStatuses(requireTeacherId(jwt), assignmentId));
	}

	@GetMapping("/proctor-events/{eventId}/evidence")
	public ResponseEntity<List<TeacherProctorEvidenceMetadata>> getEvidence(
			@PathVariable long assignmentId, @PathVariable long eventId, @AuthenticationPrincipal Jwt jwt) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(service.getEvidence(requireTeacherId(jwt), assignmentId, eventId));
	}

	@GetMapping("/proctor-events/{eventId}/evidence/{evidenceId}/access")
	public ResponseEntity<ProctorEvidenceAccessResponse> getEvidenceAccess(
			@PathVariable long assignmentId, @PathVariable long eventId, @PathVariable long evidenceId,
			@AuthenticationPrincipal Jwt jwt) {
		var result = service.getEvidenceAccess(requireTeacherId(jwt), assignmentId, eventId, evidenceId);
		if (!result.available()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Ảnh bằng chứng tạm thời chưa thể truy cập.");
		}
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(new ProctorEvidenceAccessResponse(result.url(), result.expiresAt()));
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
