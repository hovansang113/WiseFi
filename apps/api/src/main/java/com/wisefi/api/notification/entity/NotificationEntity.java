package com.wisefi.api.notification.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@DynamicUpdate
@Table(name = "notifications")
public class NotificationEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "recipient_id", nullable = false)
	private long recipientId;

	@Column(nullable = false, length = 32)
	private String role;

	@Column(nullable = false, length = 48)
	private String type;

	@Column(nullable = false, length = 255)
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String message;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private String metadata;

	@Column(name = "target_url", nullable = false, length = 512)
	private String targetUrl;

	@Column(name = "is_read", nullable = false)
	private boolean isRead;

	@Column(name = "dedupe_key", unique = true, length = 190)
	private String dedupeKey;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected NotificationEntity() {
	}

	public NotificationEntity(
			long recipientId,
			String role,
			String type,
			String title,
			String message,
			String metadata,
			String targetUrl,
			String dedupeKey,
			Instant createdAt) {
		this.recipientId = recipientId;
		this.role = role;
		this.type = type;
		this.title = title;
		this.message = message;
		this.metadata = metadata;
		this.targetUrl = targetUrl;
		this.isRead = false;
		this.dedupeKey = dedupeKey;
		this.createdAt = createdAt;
	}

	public void markAsRead() {
		this.isRead = true;
	}

	public void updateBatchContent(String message, String metadata, Instant updatedAt) {
		this.message = message;
		this.metadata = metadata;
		this.createdAt = updatedAt;
	}

	public Long getId() {
		return id;
	}

	public long getRecipientId() {
		return recipientId;
	}

	public String getRole() {
		return role;
	}

	public String getType() {
		return type;
	}

	public String getTitle() {
		return title;
	}

	public String getMessage() {
		return message;
	}

	public String getMetadata() {
		return metadata;
	}

	public String getTargetUrl() {
		return targetUrl;
	}

	public boolean isRead() {
		return isRead;
	}

	public String getDedupeKey() {
		return dedupeKey;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
