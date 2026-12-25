package com.wisefi.api.attempt.controller;

import com.wisefi.api.attempt.service.AttemptListeningService;
import com.wisefi.api.attempt.service.AttemptListeningService.ListeningStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/assignments/{assignmentId}/listening")
public class StudentListeningController {
	private final AttemptListeningService listening;

	public StudentListeningController(AttemptListeningService listening) {
		this.listening = listening;
	}

	@GetMapping
	public ResponseEntity<ListeningStatus> status(@PathVariable long assignmentId, @AuthenticationPrincipal Jwt jwt) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(listening.status(Long.parseLong(jwt.getSubject()), assignmentId));
	}

	@PostMapping("/play")
	public ResponseEntity<byte[]> play(@PathVariable long assignmentId, @AuthenticationPrincipal Jwt jwt) {
		var result = listening.play(Long.parseLong(jwt.getSubject()), assignmentId);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.header("X-Listening-Plays-Remaining", Integer.toString(result.remainingPlays()))
				.header("Accept-Ranges", "none")
				.contentType(MediaType.parseMediaType(result.contentType())).body(result.bytes());
	}
}
