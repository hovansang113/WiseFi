package com.wisefi.api.writing.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

@Entity
@Table(
		name = "writing_drafts",
		uniqueConstraints = @UniqueConstraint(
				name = "uk_writing_drafts_student_assignment",
				columnNames = {"student_id", "assignment_id"}))
public class WritingDraftEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "student_id", nullable = false)
	private long studentId;

	@Column(name = "assignment_id", nullable = false)
	private long assignmentId;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	@Column(name = "word_count", nullable = false)
	private int wordCount;

	@Version
	@Column(nullable = false)
	private long version;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected WritingDraftEntity() {
	}

	public WritingDraftEntity(long studentId, long assignmentId, String content, int wordCount) {
		this.studentId = studentId;
		this.assignmentId = assignmentId;
		this.content = content;
		this.wordCount = wordCount;
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}

	public void updateDraft(String content, int wordCount) {
		this.content = content;
		this.wordCount = wordCount;
	}

	public void touchUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public Long getId() {
		return id;
	}

	public long getStudentId() {
		return studentId;
	}

	public long getAssignmentId() {
		return assignmentId;
	}

	public String getContent() {
		return content;
	}

	public int getWordCount() {
		return wordCount;
	}

	public long getVersion() {
		return version;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
