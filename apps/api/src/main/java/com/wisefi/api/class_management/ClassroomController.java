package com.wisefi.api.class_management;

import java.util.List;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/classes")
public class ClassroomController {
    private final ClassroomService service;
    private final QrCodeGenerator qrCodeGenerator;
    private final String studentBaseUrl;

    public ClassroomController(ClassroomService service,
            QrCodeGenerator qrCodeGenerator,
            @Value("${wisefi.student.base-url:http://localhost:5174}") String studentBaseUrl) {
        this.service = service;
        this.qrCodeGenerator = qrCodeGenerator;
        this.studentBaseUrl = studentBaseUrl.replaceAll("/+$", "");
    }

    @PostMapping
    public ResponseEntity<CreatedClassroomResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody(required = false) CreateClassRequest request) {
        requireTeacher(jwt);
        if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        try {
            var created = service.create(userId(jwt), new ClassroomService.CreateClassroomDetails(
                    request.name(), request.subjectLevel(), request.academicYear(), request.term(),
                    request.submissionRule(), request.defaultRubric()));
            String inviteUrl = studentBaseUrl + "/join?code=" + URLEncoder.encode(created.joinCode(), StandardCharsets.UTF_8);
            return ResponseEntity.status(HttpStatus.CREATED).body(new CreatedClassroomResponse(
                    created.id(), created.name(), created.joinCode(), inviteUrl, qrCodeGenerator.asDataUri(inviteUrl),
                    created.subjectLevel(), created.academicYear(), created.term(), created.submissionRule(), created.defaultRubric()));
        } catch (ClassroomService.InvalidClassNameException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, invalid.getMessage());
        } catch (ClassroomService.InvalidClassSettingsException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, invalid.getMessage());
        }
    }

    @GetMapping
    public List<ClassroomSummary> list(
            @AuthenticationPrincipal Jwt jwt) {
        requireTeacher(jwt);
        return service.listForTeacher(userId(jwt));
    }

    private long userId(Jwt jwt) {
        try {
            return Long.parseLong(jwt.getSubject());
        } catch (RuntimeException invalid) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid user identity");
        }
    }

    private void requireTeacher(Jwt jwt) {
        if (jwt == null || !"teacher".equals(jwt.getClaimAsString("role"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher account required");
        }
    }

    public record CreateClassRequest(String name, String subjectLevel, String academicYear, String term, String submissionRule, String defaultRubric) {}
    public record CreatedClassroomResponse(long id, String name, String joinCode, String inviteUrl, String qrCodeDataUri,
            String subjectLevel, String academicYear, String term, String submissionRule, String defaultRubric) {}
}
