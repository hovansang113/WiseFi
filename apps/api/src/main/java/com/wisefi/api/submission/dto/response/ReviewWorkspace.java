package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.wisefi.api.grading.dto.AutomaticResult.Breakdown;

public record ReviewWorkspace(long version, String reviewStatus, String studentName, Instant submittedAt,
        String assignmentTitle, String mode, int proctorAlertCount, List<Answer> answers,
        List<Component> components, List<Suggestion> suggestions, List<Comment> comments,
        BigDecimal totalScore, BigDecimal legacyTeacherScore, List<Breakdown> topicAnalysis,
        boolean feedbackConfirmed) {
    public ReviewWorkspace(long version, String reviewStatus, String studentName, Instant submittedAt,
            String assignmentTitle, String mode, int proctorAlertCount, List<Answer> answers,
            List<Component> components, List<Suggestion> suggestions, List<Comment> comments,
            BigDecimal totalScore, BigDecimal legacyTeacherScore, List<Breakdown> topicAnalysis) {
        this(version, reviewStatus, studentName, submittedAt, assignmentTitle, mode, proctorAlertCount,
                answers, components, suggestions, comments, totalScore, legacyTeacherScore, topicAnalysis, false);
    }
    public record Answer(String id, String prompt, String text, List<Sentence> sentences,
            String section, String topic, String status, String type) {
        public Answer(String id, String prompt, String text, List<Sentence> sentences) {
            this(id, prompt, text, sentences, null, null, "review", null);
        }
        public Answer(String id, String prompt, String text, List<Sentence> sentences, String section, String topic) {
            this(id, prompt, text, sentences, section, topic, "review", null);
        }
        public Answer(String id, String prompt, String text, List<Sentence> sentences,
                String section, String topic, String status) {
            this(id, prompt, text, sentences, section, topic, status, null);
        }
    }
    public record Sentence(String id, int number, String text) {}
    public record Component(String id, String label, BigDecimal maxScore, BigDecimal aiScore,
            BigDecimal score, boolean editable, boolean confirmed) {
        public Component(String id, String label, BigDecimal maxScore, BigDecimal aiScore,
                BigDecimal score, boolean editable) {
            this(id, label, maxScore, aiScore, score, editable, false);
        }
    }
    public record Suggestion(String id, String topic, String observation, String recommendation,
            String sentenceId, String resolution, String editedText) {}
    public record Comment(String id, String sentenceId, String text) {}
}
