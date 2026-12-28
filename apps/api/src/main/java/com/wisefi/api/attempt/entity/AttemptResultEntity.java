package com.wisefi.api.attempt.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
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

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "topic_analysis")
	private String topicAnalysis;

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

	protected AttemptResultEntity() {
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

	public String getTopicAnalysis() {
		return topicAnalysis;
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
}
