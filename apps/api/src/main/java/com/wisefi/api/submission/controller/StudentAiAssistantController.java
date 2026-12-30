package com.wisefi.api.submission.controller;

import java.util.List;

import com.wisefi.api.submission.dto.request.StudentAiAssistantRequest;
import com.wisefi.api.submission.dto.request.StudentGeneralAiRequest;
import com.wisefi.api.submission.dto.request.SubmitAiPracticeRequest;
import com.wisefi.api.submission.dto.response.StudentAiConversationResponse;
import com.wisefi.api.submission.dto.response.StudentAiConversationSummaryResponse;
import com.wisefi.api.submission.dto.response.StudentGeneralAiResponse;
import com.wisefi.api.submission.service.StudentAiAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student")
public class StudentAiAssistantController {
	private final StudentAiAssistantService assistantService;

	public StudentAiAssistantController(StudentAiAssistantService assistantService) {
		this.assistantService = assistantService;
	}

	@GetMapping("/assignments/{assignmentId}/ai-assistant/{questionId}")
	public ResponseEntity<StudentAiConversationResponse> getConversation(
			@PathVariable long assignmentId,
			@PathVariable String questionId,
			@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		var conversation = assistantService.getConversation(studentId, assignmentId, questionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found."));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(conversation);
	}

	@PostMapping("/assignments/{assignmentId}/ai-assistant")
	public ResponseEntity<StudentAiConversationResponse> askAssistant(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody StudentAiAssistantRequest request) {
		long studentId = requireStudentId(jwt);
		var response = assistantService.askAssistant(studentId, assignmentId, request);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
	}

	@PostMapping("/assignments/{assignmentId}/ai-practice/submit")
	public ResponseEntity<StudentAiConversationResponse> submitPracticeWorksheet(
			@PathVariable long assignmentId,
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody SubmitAiPracticeRequest request) {
		long studentId = requireStudentId(jwt);
		var response = assistantService.submitPracticeWorksheet(studentId, assignmentId, request);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
	}

	@GetMapping("/ai-conversations")
	public ResponseEntity<List<StudentAiConversationSummaryResponse>> listConversations(
			@AuthenticationPrincipal Jwt jwt) {
		long studentId = requireStudentId(jwt);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(assistantService.listConversations(studentId));
	}

	@PostMapping("/ai-learning/ask")
	public ResponseEntity<StudentGeneralAiResponse> askGeneralLearning(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody StudentGeneralAiRequest request) {
		long studentId = requireStudentId(jwt);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(assistantService.askGeneralLearning(studentId, request));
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
