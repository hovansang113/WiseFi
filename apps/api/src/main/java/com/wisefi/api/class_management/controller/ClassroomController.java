package com.wisefi.api.class_management.controller;

import java.util.List;

import com.wisefi.api.class_management.dto.request.CreateClassRequest;
import com.wisefi.api.class_management.dto.response.ClassroomSummary;
import com.wisefi.api.class_management.dto.response.CreatedClassroomResponse;
import com.wisefi.api.class_management.service.ClassroomService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/classes")
public class ClassroomController {
    private final ClassroomService service;

    public ClassroomController(ClassroomService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<CreatedClassroomResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody(required = false) CreateClassRequest request) {
        requireTeacher(jwt);
        if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        try {
            var created = service.createWithInvite(userId(jwt), new ClassroomService.CreateClassroomDetails(
                    request.name(), request.subjectLevel(), request.academicYear(), request.term(),
                    "flexible", "general"));
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(created);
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
}
