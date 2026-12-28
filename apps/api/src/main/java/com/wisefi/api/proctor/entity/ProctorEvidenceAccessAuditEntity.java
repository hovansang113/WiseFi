package com.wisefi.api.proctor.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "proctor_evidence_access_audit")
public class ProctorEvidenceAccessAuditEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "teacher_id", nullable = false)
	private long teacherId;

	@Column(name = "assignment_id", nullable = false)
	private long assignmentId;

	@Column(name = "attempt_id")
	private Long attemptId;

	@Column(name = "event_id")
	private Long eventId;

	@Column(name = "evidence_id")
	private Long evidenceId;

	@Column(nullable = false, length = 32)
	private String outcome;

	@Column(name = "accessed_at", nullable = false)
	private Instant accessedAt;

	protected ProctorEvidenceAccessAuditEntity() {}

	public ProctorEvidenceAccessAuditEntity(long teacherId, long assignmentId, Long attemptId,
			Long eventId, Long evidenceId, String outcome, Instant accessedAt) {
		this.teacherId = teacherId;
		this.assignmentId = assignmentId;
		this.attemptId = attemptId;
		this.eventId = eventId;
		this.evidenceId = evidenceId;
		this.outcome = outcome;
		this.accessedAt = accessedAt;
	}
}
