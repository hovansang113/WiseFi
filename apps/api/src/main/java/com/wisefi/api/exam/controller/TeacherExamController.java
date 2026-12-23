package com.wisefi.api.exam.controller;

import java.util.List;

import com.wisefi.api.assignment.dto.AssignExamRequest;
import com.wisefi.api.assignment.dto.response.AssignedExamResponse;
import com.wisefi.api.assignment.service.ExamAssignmentService;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
import com.wisefi.api.exam.dto.request.SaveExamDraftRequest;
import com.wisefi.api.exam.dto.response.ExamVersionResponse;
import com.wisefi.api.exam.dto.response.GeneratedExamResponse;
import com.wisefi.api.exam.service.ExamDraftService;
import com.wisefi.api.exam.service.ExamGenerationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/teacher/exams")
public class TeacherExamController {
	private final ExamGenerationService generation;
	private final ExamDraftService drafts;
	private final ExamAssignmentService assignments;

	public TeacherExamController(ExamGenerationService generation, ExamDraftService drafts,
			ExamAssignmentService assignments) {
		this.generation = generation;
		this.drafts = drafts;
		this.assignments = assignments;
	}

	@PostMapping(value = "/generate", consumes = MediaType.APPLICATION_JSON_VALUE)
	public GeneratedExamResponse generate(@Valid @RequestBody GenerateExamRequest request) {
		return generation.generate(request, null);
	}

	@PostMapping(value = "/generate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public GeneratedExamResponse generateFromFile(@Valid @RequestPart("request") GenerateExamRequest request,
			@RequestPart("file") MultipartFile file) {
		return generation.generate(request, file);
	}

	@GetMapping
	public List<ExamVersionResponse.Summary> list(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page) {
		return drafts.list(teacherId(jwt), page);
	}

	@GetMapping("/versions/{id}")
	public ExamVersionResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		return drafts.get(teacherId(jwt), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ExamVersionResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SaveExamDraftRequest request) {
		return drafts.create(teacherId(jwt), request);
	}

	@PutMapping("/versions/{id}")
	public ExamVersionResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@Valid @RequestBody SaveExamDraftRequest request) {
		return drafts.update(teacherId(jwt), id, request);
	}

	@PostMapping("/versions/{id}/approve")
	public ExamVersionResponse approve(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		return drafts.approve(teacherId(jwt), id);
	}

	@PostMapping("/versions/{id}/assignments")
	@ResponseStatus(HttpStatus.CREATED)
	public List<AssignedExamResponse> assign(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@Valid @RequestBody AssignExamRequest request) {
		return assignments.assign(teacherId(jwt), id, request);
	}

	private static long teacherId(Jwt jwt) {
		try {
			return Long.parseLong(jwt.getSubject());
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản giáo viên không hợp lệ.");
		}
	}
}
