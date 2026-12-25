package com.wisefi.api.exam.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "exam_versions")
public class ExamVersionEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "exam_id", nullable = false, updatable = false)
	private long examId;

	@Column(name = "version_no", nullable = false, updatable = false)
	private int versionNo;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String instructions;

	@Column(name = "authoring_prompt", nullable = false, columnDefinition = "TEXT")
	private String authoringPrompt;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "source_refs", nullable = false)
	private String sourceRefs;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private String questions;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "answer_key", nullable = false)
	private String answerKey;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "exam_layout")
	private String examLayout;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "answer_explanations")
	private String answerExplanations;

	@Column(name = "listening_file_name", insertable = false, updatable = false)
	private String listeningFileName;

	@Column(name = "listening_content_type", insertable = false, updatable = false)
	private String listeningContentType;

	@Column(name = "listening_max_plays", insertable = false, updatable = false)
	private Integer listeningMaxPlays;

	@Column(name = "approved_by")
	private Long approvedBy;

	@Column(name = "approved_at")
	private Instant approvedAt;

	protected ExamVersionEntity() {
	}

	public ExamVersionEntity(long examId) {
		this.examId = examId;
		this.versionNo = 1;
	}

	public void edit(String title, String instructions, String authoringPrompt, String sourceRefs,
			String questions, String answerKey, String examLayout, String answerExplanations) {
		this.title = title;
		this.instructions = instructions;
		this.authoringPrompt = authoringPrompt;
		this.sourceRefs = sourceRefs;
		this.questions = questions;
		this.answerKey = answerKey;
		this.examLayout = examLayout;
		this.answerExplanations = answerExplanations;
	}

	public void approve(long teacherId, Instant now) {
		this.approvedBy = teacherId;
		this.approvedAt = now;
	}

	public Long getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getInstructions() {
		return instructions;
	}

	public String getAuthoringPrompt() {
		return authoringPrompt;
	}

	public String getSourceRefs() {
		return sourceRefs;
	}

	public String getQuestions() {
		return questions;
	}

	public String getAnswerKey() {
		return answerKey;
	}

	public String getExamLayout() {
		return examLayout;
	}

	public String getAnswerExplanations() {
		return answerExplanations;
	}

	public String getListeningFileName() {
		return listeningFileName;
	}

	public String getListeningContentType() {
		return listeningContentType;
	}

	public Integer getListeningMaxPlays() {
		return listeningMaxPlays;
	}

	public Instant getApprovedAt() {
		return approvedAt;
	}
}
