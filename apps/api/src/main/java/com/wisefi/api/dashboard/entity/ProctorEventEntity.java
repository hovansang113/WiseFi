package com.wisefi.api.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "proctor_events")
public class ProctorEventEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "attempt_id", nullable = false)
	private long attemptId;

	@Column(name = "event_type", nullable = false, length = 32)
	private String eventType;

	protected ProctorEventEntity() {
	}

	public Long getId() {
		return id;
	}

	public long getAttemptId() {
		return attemptId;
	}

	public String getEventType() {
		return eventType;
	}
}
