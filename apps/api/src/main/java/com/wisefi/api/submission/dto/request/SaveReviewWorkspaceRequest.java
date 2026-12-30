package com.wisefi.api.submission.dto.request;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.Comment;

public record SaveReviewWorkspaceRequest(@Min(0) long version,
        @NotNull @Size(max=500) Map<String, BigDecimal> scores,
        @NotNull @Size(max=500) List<Comment> comments,
        @NotNull @Size(max=100) List<@Valid Resolution> suggestions, boolean markReviewed,
        @NotNull @Size(max=500) Set<String> confirmedComponentIds, boolean feedbackConfirmed) {
    public SaveReviewWorkspaceRequest(long version, Map<String, BigDecimal> scores, List<Comment> comments,
            List<Resolution> suggestions, boolean markReviewed) {
        this(version, scores, comments, suggestions, markReviewed, Set.of(), false);
    }
    public record Resolution(@NotBlank String id, @NotBlank String resolution, String editedText) {}
}
