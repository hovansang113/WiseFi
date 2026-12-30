package com.wisefi.api.submission.controller;

import java.util.Map;
import com.wisefi.api.submission.service.ReviewWorkspaceService;
import com.wisefi.api.submission.dto.response.ReviewWorkspace;
import com.wisefi.api.submission.dto.response.ReviewAuditResponse;
import com.wisefi.api.submission.dto.request.SaveReviewWorkspaceRequest;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ReviewWorkspaceController {
    private final ReviewWorkspaceService service;
    private static final String PATH="/api/teacher/classes/{classId}/assignments/{assignmentId}/submissions/{attemptId}/workspace";
    public ReviewWorkspaceController(ReviewWorkspaceService service) {this.service=service;}
    @GetMapping(PATH)
    public ResponseEntity<ReviewWorkspace> get(@PathVariable long classId,@PathVariable long assignmentId,
            @PathVariable long attemptId,@AuthenticationPrincipal Jwt jwt) {
        return response(service.get(identity(jwt,"teacher"),classId,assignmentId,attemptId));
    }
    @PutMapping(PATH)
    public ResponseEntity<ReviewWorkspace> save(@PathVariable long classId,@PathVariable long assignmentId,
            @PathVariable long attemptId,@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody SaveReviewWorkspaceRequest body) {
        return response(service.save(identity(jwt,"teacher"),classId,assignmentId,attemptId,body));
    }
    @PutMapping(PATH + "/correction")
    public ResponseEntity<ReviewWorkspace> correct(@PathVariable long classId,@PathVariable long assignmentId,
            @PathVariable long attemptId,@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody SaveReviewWorkspaceRequest body) {
        return response(service.correctAfterRelease(identity(jwt,"teacher"),classId,assignmentId,attemptId,body));
    }
    @GetMapping(PATH + "/audit")
    public ResponseEntity<ReviewAuditResponse> audit(@PathVariable long classId,@PathVariable long assignmentId,
            @PathVariable long attemptId,@AuthenticationPrincipal Jwt jwt) {
        return response(service.audit(identity(jwt,"teacher"),classId,assignmentId,attemptId));
    }
    @GetMapping("/api/student/assignments/{assignmentId}/review-comments")
    public ResponseEntity<Map<String,Object>> comments(@PathVariable long assignmentId,@AuthenticationPrincipal Jwt jwt) {
        return response(service.studentComments(identity(jwt,"student"),assignmentId));
    }
    private static long identity(Jwt jwt,String role) {
        if(jwt==null || !role.equals(jwt.getClaimAsString("role"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        try{return Long.parseLong(jwt.getSubject());}catch(RuntimeException ex){throw new ResponseStatusException(HttpStatus.FORBIDDEN);}
    }
    private static <T> ResponseEntity<T> response(T body) {return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
}
