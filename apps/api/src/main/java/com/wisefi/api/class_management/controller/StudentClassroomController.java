package com.wisefi.api.class_management.controller;

import com.wisefi.api.class_management.dto.request.JoinClassRequest;
import com.wisefi.api.class_management.dto.response.JoinedClassroomResponse;
import com.wisefi.api.class_management.service.ClassroomJoinService;
import com.wisefi.api.class_management.service.ClassroomJoinService.JoinClassException;
import com.wisefi.api.class_management.service.ClassroomJoinService.JoinErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/student/classes")
public class StudentClassroomController {
	private final ClassroomJoinService joinService;

	public StudentClassroomController(ClassroomJoinService joinService) {
		this.joinService = joinService;
	}

	@PostMapping("/join")
	public ResponseEntity<JoinedClassroomResponse> joinClass(
			@AuthenticationPrincipal Jwt jwt,
			@RequestBody(required = false) JoinClassRequest request) {
		long studentId = requireStudentId(jwt);
		String code = request == null ? null : request.code();
		JoinedClassroomResponse joined = joinService.joinByCode(studentId, code);
		return ResponseEntity.status(HttpStatus.CREATED).body(joined);
	}

	@ExceptionHandler(JoinClassException.class)
	ResponseEntity<ProblemDetail> handleJoinClassException(JoinClassException exception) {
		HttpStatus status = mapStatus(exception.errorCode());
		ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, exception.getMessage());
		detail.setProperty("errorCode", exception.errorCode().name());
		return ResponseEntity.status(status).body(detail);
	}

	private static HttpStatus mapStatus(JoinErrorCode errorCode) {
		return switch (errorCode) {
			case EMPTY_CODE, INVALID_FORMAT -> HttpStatus.BAD_REQUEST;
			case STUDENT_NOT_ACTIVE -> HttpStatus.FORBIDDEN;
			case CODE_NOT_FOUND -> HttpStatus.NOT_FOUND;
			case ALREADY_JOINED -> HttpStatus.CONFLICT;
			case CLASS_LOCKED -> HttpStatus.GONE;
		};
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
