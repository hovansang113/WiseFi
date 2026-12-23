package com.wisefi.api.exam.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "exams")
public class ExamEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "owner_teacher_id", nullable = false, updatable = false)
	private long ownerTeacherId;

	protected ExamEntity() {}

	public ExamEntity(long ownerTeacherId) {
		this.ownerTeacherId = ownerTeacherId;
	}

	public Long getId() {
		return id;
	}
}
