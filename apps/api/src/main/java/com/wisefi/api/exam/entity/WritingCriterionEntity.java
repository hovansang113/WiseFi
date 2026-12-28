package com.wisefi.api.exam.entity;

import com.wisefi.api.exam.dto.ExamLayout;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "teacher_writing_criteria")
public class WritingCriterionEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "teacher_id", nullable = false, updatable = false)
	private long teacherId;

	@Column(nullable = false, length = ExamLayout.MAX_CRITERION_LENGTH)
	private String description;

	protected WritingCriterionEntity() {
	}

	public WritingCriterionEntity(long teacherId, String description) {
		this.teacherId = teacherId;
		this.description = description;
	}

	public void changeDescription(String description) {
		this.description = description;
	}

	public Long getId() {
		return id;
	}

	public String getDescription() {
		return description;
	}
}
