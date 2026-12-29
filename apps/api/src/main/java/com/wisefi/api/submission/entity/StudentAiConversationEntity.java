package com.wisefi.api.submission.entity;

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
@Table(name = "student_ai_conversations")
public class StudentAiConversationEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "student_id", nullable = false)
	private Long studentId;

	@Column(name = "assignment_id", nullable = false)
	private Long assignmentId;

	@Column(name = "attempt_id", nullable = false)
	private Long attemptId;

	@Column(name = "question_id", nullable = false, length = 120)
	private String questionId;

	@Column(name = "question_type", nullable = false, length = 40)
	private String questionType;

	@Column(name = "section_label", length = 200)
	private String sectionLabel;

	@Column(name = "topic_label", length = 160)
	private String topicLabel;

	@Column(name = "question_preview", nullable = false, length = 300)
	private String questionPreview;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "practice_worksheet")
	private String practiceWorksheet;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "practice_evaluation")
	private String practiceEvaluation;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected StudentAiConversationEntity() {
	}

	public StudentAiConversationEntity(
			Long studentId, Long assignmentId, Long attemptId, String questionId,
			String questionType, String sectionLabel, String topicLabel,
			String questionPreview, Instant now) {
		this.studentId = studentId;
		this.assignmentId = assignmentId;
		this.attemptId = attemptId;
		this.questionId = questionId;
		this.questionType = questionType;
		this.sectionLabel = sectionLabel;
		this.topicLabel = topicLabel;
		this.questionPreview = questionPreview;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public void touch(Instant now) {
		this.updatedAt = now;
	}

	public void updatePracticeWorksheet(String worksheetJson, Instant now) {
		this.practiceWorksheet = worksheetJson;
		this.practiceEvaluation = null;
		this.updatedAt = now;
	}

	public void recordPracticeEvaluation(String evaluationJson, Instant now) {
		this.practiceEvaluation = evaluationJson;
		this.updatedAt = now;
	}

	public Long getId() {
		return id;
	}

	public Long getStudentId() {
		return studentId;
	}

	public Long getAssignmentId() {
		return assignmentId;
	}

	public Long getAttemptId() {
		return attemptId;
	}

	public String getQuestionId() {
		return questionId;
	}

	public String getQuestionType() {
		return questionType;
	}

	public String getSectionLabel() {
		return sectionLabel;
	}

	public String getTopicLabel() {
		return topicLabel;
	}

	public String getQuestionPreview() {
		return questionPreview;
	}

	public String getPracticeWorksheet() {
		return practiceWorksheet;
	}

	public String getPracticeEvaluation() {
		return practiceEvaluation;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
