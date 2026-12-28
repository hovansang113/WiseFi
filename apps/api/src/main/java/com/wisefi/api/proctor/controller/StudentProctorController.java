package com.wisefi.api.proctor.controller;

import com.wisefi.api.proctor.dto.ProctorEventRequest;
import com.wisefi.api.proctor.dto.ProctorEventResponse;
import com.wisefi.api.proctor.dto.ProctorEvidenceResponse;
import com.wisefi.api.proctor.service.ProctorEventService;
import com.wisefi.api.proctor.service.ProctorEvidenceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student/attempts/{attemptId}/proctor-events")
public class StudentProctorController {
	private final ProctorEventService events;
	private final ProctorEvidenceService evidence;

	public StudentProctorController(ProctorEventService events, ProctorEvidenceService evidence) {
		this.events = events;
		this.evidence = evidence;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ProctorEventResponse recordEvent(@PathVariable long attemptId,
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProctorEventRequest request) {
		return events.record(requireStudentId(jwt), attemptId, request);
	}

	@PostMapping(value = "/{eventId}/evidence", consumes = "multipart/form-data")
	@ResponseStatus(HttpStatus.CREATED)
	public ProctorEvidenceResponse uploadEvidence(@PathVariable long attemptId, @PathVariable long eventId,
			@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) {
		return evidence.upload(requireStudentId(jwt), attemptId, eventId, file);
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
