package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.wisefi.api.grading.dto.AutomaticResult.Breakdown;

public record ReviewWorkspace(long version, String reviewStatus, String studentName, Instant submittedAt,
        String assignmentTitle, String mode, int proctorAlertCount, List<Answer> answers,
        List<Component> components, List<Suggestion> suggestions, List<Comment> comments,
        BigDecimal totalScore, BigDecimal legacyTeacherScore, List<Breakdown> topicAnalysis) {
    public record Answer(String id, String prompt, String text, List<Sentence> sentences) {}
    public record Sentence(String id, int number, String text) {}
    public record Component(String id, String label, BigDecimal maxScore, BigDecimal aiScore,
            BigDecimal score, boolean editable) {}
    public record Suggestion(String id, String topic, String observation, String recommendation,
            String sentenceId, String resolution, String editedText) {}
    public record Comment(String id, String sentenceId, String text) {}
}
