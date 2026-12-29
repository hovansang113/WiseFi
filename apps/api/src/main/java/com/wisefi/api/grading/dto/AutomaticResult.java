package com.wisefi.api.grading.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record AutomaticResult(
		BigDecimal score, int correctCount, int incorrectCount, int blankCount,
		Instant gradedAt, ScoreDetails details, String analysisStatus, List<FeedbackNote> feedback) {

	public record ScoreDetails(int version, int reviewCount, BigDecimal possiblePoints,
			List<Breakdown> sections, List<Breakdown> topics, Map<String, ItemResult> items,
			Map<String, List<BigDecimal>> rubricScores) {
		public ScoreDetails(int version, int reviewCount, BigDecimal possiblePoints, List<Breakdown> sections,
				List<Breakdown> topics, Map<String, ItemResult> items) {
			this(version, reviewCount, possiblePoints, sections, topics, items, null);
		}
	}

	public record Breakdown(String label, int correct, int incorrect, int blank, int review) {
	}

	public record ItemResult(String status, String topic) {
	}

	public record FeedbackNote(String topic, String observation, String recommendation, String reviewKey, Integer sentenceNumber) {
		public FeedbackNote(String topic, String observation, String recommendation) {
			this(topic, observation, recommendation, null, null);
		}
	}
}
