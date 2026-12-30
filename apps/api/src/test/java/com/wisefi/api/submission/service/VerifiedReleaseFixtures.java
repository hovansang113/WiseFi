package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.wisefi.api.submission.dto.response.ReviewWorkspace;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.Answer;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.Component;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.Sentence;
import com.wisefi.api.submission.dto.response.ReviewWorkspace.Suggestion;

/** Deterministic synthetic review states for release verification tests. */
final class VerifiedReleaseFixtures {
    private VerifiedReleaseFixtures() {}

    static ReviewWorkspace unconfirmedScore() {
        return workspace(List.of(new Component("q1:criterion:0", "Content", BigDecimal.TEN,
                new BigDecimal("8"), new BigDecimal("8"), true, false)), List.of(), true, 0);
    }

    static ReviewWorkspace missingScore() {
        return workspace(List.of(new Component("q1:criterion:0", "Content", BigDecimal.TEN,
                new BigDecimal("8"), null, true, false)), List.of(), true, 0);
    }

    static ReviewWorkspace pendingFeedback() {
        return workspace(List.of(new Component("q1:criterion:0", "Content", BigDecimal.TEN,
                new BigDecimal("8"), new BigDecimal("8"), true, true)),
                List.of(new Suggestion("ai-1", "Grammar", "Observation", "Suggestion", "q1:1", "pending", null)), true, 0);
    }

    static ReviewWorkspace verifiedWithProctorAlert() {
        return workspace(List.of(new Component("q1:criterion:0", "Content", BigDecimal.TEN,
                new BigDecimal("8"), new BigDecimal("8"), true, true)), List.of(), true, 2);
    }

    static ReviewWorkspace emptyFeedbackUnconfirmed() {
        return workspace(List.of(new Component("criterion", "Content", BigDecimal.TEN,
                new BigDecimal("8"), new BigDecimal("8"), true, true)), List.of(), false, 0);
    }

    private static ReviewWorkspace workspace(List<Component> components, List<Suggestion> suggestions,
            boolean feedbackConfirmed, int proctorAlerts) {
        return new ReviewWorkspace(3, "pending_review", "Synthetic Student", Instant.parse("2026-12-01T10:00:00Z"),
                "Synthetic Exam", "exam", proctorAlerts,
                List.of(new Answer("q1", "Synthetic prompt", "A sample answer.",
                        List.of(new Sentence("q1:1", 1, "A sample answer.")))),
                components, suggestions, List.of(), new BigDecimal("8.000"), null, List.of(), feedbackConfirmed);
    }
}
