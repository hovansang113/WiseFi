package com.wisefi.api.exam.controller;

import java.util.List;

import com.wisefi.api.exam.dto.request.ImportWritingCriteriaRequest;
import com.wisefi.api.exam.dto.request.SaveWritingCriterionRequest;
import com.wisefi.api.exam.dto.response.ImportWritingCriteriaResponse;
import com.wisefi.api.exam.dto.response.WritingCriterionResponse;
import com.wisefi.api.exam.service.WritingCriterionService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/teacher/writing-criteria")
public class TeacherWritingCriterionController {
	private final WritingCriterionService criteria;

	public TeacherWritingCriterionController(WritingCriterionService criteria) {
		this.criteria = criteria;
	}

	@GetMapping
	public ResponseEntity<List<WritingCriterionResponse>> list(@AuthenticationPrincipal Jwt jwt) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(criteria.list(teacherId(jwt)));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public WritingCriterionResponse create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody SaveWritingCriterionRequest request) {
		return criteria.create(teacherId(jwt), request.description());
	}

	@PostMapping(value = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public List<String> previewImport(@RequestPart("file") MultipartFile file) {
		return criteria.previewImport(file);
	}

	@PostMapping(value = "/import", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ImportWritingCriteriaResponse importCriteria(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ImportWritingCriteriaRequest request) {
		return criteria.importCriteria(teacherId(jwt), request);
	}

	@PutMapping("/{id}")
	public WritingCriterionResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
			@Valid @RequestBody SaveWritingCriterionRequest request) {
		return criteria.update(teacherId(jwt), id, request.description());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
		criteria.delete(teacherId(jwt), id);
	}

	private static long teacherId(Jwt jwt) {
		try {
			return Long.parseLong(jwt.getSubject());
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản giáo viên không hợp lệ.");
		}
	}
}
