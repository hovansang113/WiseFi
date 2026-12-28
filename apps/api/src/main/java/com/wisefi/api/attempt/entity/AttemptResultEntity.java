package com.wisefi.api.attempt.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@DynamicUpdate
@Table(name = "attempt_results")
public class AttemptResultEntity {
	@Id
	@Column(name = "attempt_id")
	private Long attemptId;

	@Column(name = "grading_status", nullable = false, length = 32)
	private String gradingStatus;

	@Column(precision = 12, scale = 3)
	private BigDecimal score;

	@Column(name = "correct_count")
	private Integer correctCount;

	@Column(name = "incorrect_count")
	private Integer incorrectCount;

	@Column(name = "blank_count")
	private Integer blankCount;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "item_results")
	private String itemResults;

	@Column(name = "graded_at")
	private Instant gradedAt;

	@Column(name = "analysis_status", nullable = false)
	private String analysisStatus;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "topic_analysis")
	private String topicAnalysis;

	@Column(name = "analyzed_at")
	private Instant analyzedAt;

	protected AttemptResultEntity() {
	}

	public AttemptResultEntity(long attemptId, BigDecimal score, int correct, int incorrect, int blank,
			String itemResults, Instant now, boolean hasEvidence) {
		this.attemptId = attemptId;
		this.gradingStatus = "ready";
		this.score = score;
		this.correctCount = correct;
		this.incorrectCount = incorrect;
		this.blankCount = blank;
		this.itemResults = itemResults;
		this.gradedAt = now;
		this.analysisStatus = hasEvidence ? "queued" : "insufficient_evidence";
		this.analyzedAt = hasEvidence ? null : now;
	}

	public AttemptResultEntity(long attemptId) {
		this.attemptId = attemptId;
		this.gradingStatus = "failed";
		this.analysisStatus = "waiting";
	}

	public void completeAnalysis(String topicAnalysis, Instant now) {
		this.analysisStatus = "ready";
		this.topicAnalysis = topicAnalysis;
		this.analyzedAt = now;
	}

	public void failAnalysis() {
		this.analysisStatus = "failed";
	}

	public Long getAttemptId() {
		return attemptId;
	}

	public String getGradingStatus() {
		return gradingStatus;
	}

	public BigDecimal getScore() {
		return score;
	}

	public Integer getCorrectCount() {
		return correctCount;
	}

	public Integer getIncorrectCount() {
		return incorrectCount;
	}

	public Integer getBlankCount() {
		return blankCount;
	}

	public String getItemResults() {
		return itemResults;
	}

	public Instant getGradedAt() {
		return gradedAt;
	}

	public String getAnalysisStatus() {
		return analysisStatus;
	}

	public String getTopicAnalysis() {
		return topicAnalysis;
	}
}
