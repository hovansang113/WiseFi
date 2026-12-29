package com.wisefi.api.submission.dto.request;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.Comment;

public record SaveReviewWorkspaceRequest(@Min(0) long version,
        @NotNull @Size(max=500) Map<String, BigDecimal> scores,
        @NotNull @Size(max=500) List<Comment> comments,
        @NotNull @Size(max=100) List<@Valid Resolution> suggestions, boolean markReviewed) {
    public record Resolution(@NotBlank String id, @NotBlank String resolution, String editedText) {}
}
