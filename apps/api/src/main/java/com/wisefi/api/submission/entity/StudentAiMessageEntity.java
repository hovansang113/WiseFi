package com.wisefi.api.submission.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "student_ai_messages")
public class StudentAiMessageEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "conversation_id", nullable = false)
	private Long conversationId;

	@Column(nullable = false, length = 16)
	private String role;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	@Column(name = "off_topic", nullable = false)
	private boolean offTopic;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected StudentAiMessageEntity() {
	}

	public StudentAiMessageEntity(Long conversationId, String role, String content, boolean offTopic, Instant createdAt) {
		this.conversationId = conversationId;
		this.role = role;
		this.content = content;
		this.offTopic = offTopic;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public Long getConversationId() {
		return conversationId;
	}

	public String getRole() {
		return role;
	}

	public String getContent() {
		return content;
	}

	public boolean isOffTopic() {
		return offTopic;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
