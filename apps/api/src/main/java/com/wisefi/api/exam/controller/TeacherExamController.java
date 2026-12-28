package com.wisefi.api.exam.controller;

import java.util.List;

import com.wisefi.api.assignment.dto.AssignExamRequest;
import com.wisefi.api.assignment.dto.UpdateAssignmentManagementRequest;
import com.wisefi.api.assignment.dto.response.AssignedExamResponse;
import com.wisefi.api.assignment.service.ExamAssignmentService;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
import com.wisefi.api.exam.dto.request.SaveExamDraftRequest;
import com.wisefi.api.exam.dto.response.ExamVersionResponse;
import com.wisefi.api.exam.dto.response.GeneratedExamResponse;
import com.wisefi.api.exam.dto.response.ListeningAudioInfo;
import com.wisefi.api.exam.service.ExamDraftService;
import com.wisefi.api.exam.service.ExamGenerationService;
import com.wisefi.api.exam.service.ExamListeningAudioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
	private final ExamListeningAudioService listeningAudio;

	public TeacherExamController(ExamGenerationService generation, ExamDraftService drafts,
			ExamAssignmentService assignments, ExamListeningAudioService listeningAudio) {
		this.generation = generation;
		this.drafts = drafts;
		this.assignments = assignments;
		this.listeningAudio = listeningAudio;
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

	@PostMapping(value = "/generate-with-listening", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ExamVersionResponse generateWithListening(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestPart("request") GenerateExamRequest request,
			@RequestPart(name = "file", required = false) MultipartFile sourceFile,
			@RequestPart("listeningAudio") MultipartFile audio, @RequestParam int maxPlays,
			@RequestParam(defaultValue = "") @Size(max = 160) String title) {
		return listeningAudio.generateDraft(teacherId(jwt), request, sourceFile, audio, maxPlays, title);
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

	@PutMapping(value = "/versions/{id}/listening", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ListeningAudioInfo saveListening(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@RequestPart(name = "file", required = false) MultipartFile file, @RequestParam int maxPlays) {
		return listeningAudio.save(teacherId(jwt), id, file, maxPlays);
	}

	@GetMapping("/versions/{id}/listening/audio")
	public ResponseEntity<byte[]> previewListening(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		var track = listeningAudio.preview(teacherId(jwt), id);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.contentType(MediaType.parseMediaType(track.contentType())).body(track.bytes());
	}

	@PostMapping("/versions/{id}/assignments")
	@ResponseStatus(HttpStatus.CREATED)
	public List<AssignedExamResponse> assign(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@Valid @RequestBody AssignExamRequest request) {
		return assignments.assign(teacherId(jwt), id, request);
	}

	@PutMapping("/assignments/{assignmentId}/management")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateAssignmentManagement(@AuthenticationPrincipal Jwt jwt,
			@PathVariable long assignmentId, @Valid @RequestBody UpdateAssignmentManagementRequest request) {
		assignments.updateManagement(teacherId(jwt), assignmentId, request);
	}

	private static long teacherId(Jwt jwt) {
		try {
			return Long.parseLong(jwt.getSubject());
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản giáo viên không hợp lệ.");
		}
	}
}
