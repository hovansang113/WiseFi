package com.wisefi.api.proctor.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "proctor_evidence")
public class ProctorEvidenceEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "event_id", nullable = false)
	private long eventId;

	@Column(name = "attempt_id", nullable = false)
	private long attemptId;

	@Column(name = "evidence_no", nullable = false)
	private int evidenceNo;

	@Column(name = "public_id", nullable = false, length = 255)
	private String publicId;

	@Column(name = "image_format", nullable = false, length = 8)
	private String format;

	@Column(name = "byte_size", nullable = false)
	private int byteSize;

	@Column(name = "width_px", nullable = false)
	private int width;

	@Column(name = "height_px", nullable = false)
	private int height;

	@Column(name = "sha256", nullable = false, length = 64)
	private String sha256;

	@Column(name = "uploaded_at", nullable = false)
	private Instant uploadedAt;

	protected ProctorEvidenceEntity() {
	}

	public ProctorEvidenceEntity(long eventId, long attemptId, int evidenceNo, String publicId, String format,
			int byteSize, int width, int height, String sha256, Instant uploadedAt) {
		this.eventId = eventId;
		this.attemptId = attemptId;
		this.evidenceNo = evidenceNo;
		this.publicId = publicId;
		this.format = format;
		this.byteSize = byteSize;
		this.width = width;
		this.height = height;
		this.sha256 = sha256;
		this.uploadedAt = uploadedAt;
	}

	public Long getId() { return id; }
	public long getEventId() { return eventId; }
	public long getAttemptId() { return attemptId; }
	public int getEvidenceNo() { return evidenceNo; }
	public String getPublicId() { return publicId; }
	public String getFormat() { return format; }
	public int getByteSize() { return byteSize; }
	public int getWidth() { return width; }
	public int getHeight() { return height; }
	public String getSha256() { return sha256; }
	public Instant getUploadedAt() { return uploadedAt; }
}
