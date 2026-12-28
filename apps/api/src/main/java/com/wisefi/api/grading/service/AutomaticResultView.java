package com.wisefi.api.grading.service;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.grading.dto.AutomaticResult;
import com.wisefi.api.grading.dto.AutomaticResult.FeedbackNote;
import com.wisefi.api.grading.dto.AutomaticResult.ScoreDetails;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class AutomaticResultView {
	private static final TypeReference<List<FeedbackNote>> NOTES = new TypeReference<>() {};
	private final ObjectMapper mapper;
	private final GroqFeedbackClient client;

	public AutomaticResultView(ObjectMapper mapper, GroqFeedbackClient client) {
		this.mapper = mapper;
		this.client = client;
	}

	public AutomaticResult read(AttemptResultEntity row) {
		return read(row.getScore(), row.getCorrectCount(), row.getIncorrectCount(), row.getBlankCount(),
				row.getGradedAt(), row.getItemResults(), row.getAnalysisStatus(), row.getTopicAnalysis());
	}

	public AutomaticResult read(BigDecimal score, Integer correct, Integer incorrect, Integer blank,
			Instant gradedAt, String itemResults, String analysisStatus, String topicAnalysis) {
		if (itemResults == null || correct == null || incorrect == null || blank == null) {
			return null;
		}
		var json = mapper.readTree(itemResults);
		if (json.path("version").asInt(-1) != 1 || !json.path("items").isObject()) {
			return null;
		}
		var details = mapper.treeToValue(json, ScoreDetails.class);
		String status = "queued".equals(analysisStatus) && !client.isEnabled() ? "unavailable" : analysisStatus;
		return new AutomaticResult(details.possiblePoints().signum() == 0 ? null : score,
				correct, incorrect, blank, gradedAt, details, status,
				topicAnalysis == null ? List.of() : mapper.readValue(topicAnalysis, NOTES));
	}
}
