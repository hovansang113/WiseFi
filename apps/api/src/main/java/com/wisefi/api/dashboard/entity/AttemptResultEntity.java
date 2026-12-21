package com.wisefi.api.dashboard.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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
}
