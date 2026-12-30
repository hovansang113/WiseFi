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

	@Column(name = "review_status", nullable = false, length = 32)
	private String reviewStatus;

	@Column(name = "ai_draft_score", precision = 12, scale = 3)
	private BigDecimal aiDraftScore;

	@Column(name = "teacher_score", precision = 12, scale = 3)
	private BigDecimal teacherScore;

	@Column(name = "reviewed_at")
	private Instant reviewedAt;

	@Column(name = "released_at")
	private Instant releasedAt;

	@Column(name = "results_viewed_at")
	private Instant resultsViewedAt;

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
		this.reviewStatus = "ai_processing";
	}

	public AttemptResultEntity(long attemptId) {
		this.attemptId = attemptId;
		this.gradingStatus = "failed";
		this.analysisStatus = "waiting";
		this.reviewStatus = "ai_processing";
	}

	public void completeAnalysis(String topicAnalysis, Instant now) {
		this.analysisStatus = "ready";
		this.topicAnalysis = topicAnalysis;
		this.analyzedAt = now;
	}

	public void failAnalysis() {
		this.analysisStatus = "failed";
	}

	public void prepareForReview(BigDecimal draftScore) {
		this.reviewStatus = "pending_review";
		this.aiDraftScore = draftScore;
	}

	public void recordAiDraftScore(BigDecimal draftScore) {
		this.aiDraftScore = draftScore;
	}

	public void recordRubricResults(String itemResults) { this.itemResults = itemResults; }

	public void resetTeacherReview() {
		this.teacherScore = null;
		this.reviewedAt = null;
		this.reviewStatus = "pending_review";
	}

	public void approve(BigDecimal score, Instant now) {
		this.teacherScore = score;
		this.reviewedAt = now;
		this.reviewStatus = "approved";
	}

	public void release(Instant now) {
		this.releasedAt = now;
		this.reviewStatus = "sent";
	}

	public void correctPublishedScore(BigDecimal score, Instant now) {
		if (!"sent".equals(this.reviewStatus)) throw new IllegalStateException("Only released results can be corrected.");
		this.teacherScore = score;
		this.reviewedAt = now;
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

	public Instant getAnalyzedAt() {
		return analyzedAt;
	}

	public String getReviewStatus() {
		return reviewStatus;
	}

	public BigDecimal getAiDraftScore() {
		return aiDraftScore;
	}

	public BigDecimal getTeacherScore() {
		return teacherScore;
	}

	public Instant getReviewedAt() {
		return reviewedAt;
	}

	public Instant getReleasedAt() {
		return releasedAt;
	}

	public Instant getResultsViewedAt() {
		return resultsViewedAt;
	}
}
