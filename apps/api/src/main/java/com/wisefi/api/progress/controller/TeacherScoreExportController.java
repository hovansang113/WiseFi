package com.wisefi.api.progress.controller;

import java.nio.charset.StandardCharsets;

import com.wisefi.api.progress.dto.response.TeacherScoreExportSummaryResponse;
import com.wisefi.api.progress.service.TeacherScoreExportService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
public class TeacherScoreExportController {
	private final TeacherScoreExportService exportService;

	public TeacherScoreExportController(TeacherScoreExportService exportService) {
		this.exportService = exportService;
	}

	@GetMapping("/{classId}/scores/export/summary")
	public ResponseEntity<TeacherScoreExportSummaryResponse> getExportSummary(
			@PathVariable long classId,
			@RequestParam(name = "assignmentId", required = false) Long assignmentId,
			@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var summary = exportService.getExportSummary(teacherId, classId, assignmentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom or assignment not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(summary);
	}

	@GetMapping("/{classId}/scores/export")
	public ResponseEntity<byte[]> exportScores(
			@PathVariable long classId,
			@RequestParam(name = "assignmentId", required = false) Long assignmentId,
			@RequestParam(name = "format", defaultValue = TeacherScoreExportService.FORMAT_XLSX) String format,
			@AuthenticationPrincipal Jwt jwt) {
		long teacherId = requireTeacherId(jwt);
		var exported = exportService.exportScores(teacherId, classId, assignmentId, format)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classroom or assignment not found."));
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(exported.filename(), StandardCharsets.UTF_8)
				.build();
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.contentType(MediaType.parseMediaType(exported.contentType()))
				.body(exported.content());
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
