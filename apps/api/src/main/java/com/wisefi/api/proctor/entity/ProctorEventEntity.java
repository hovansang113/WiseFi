package com.wisefi.api.proctor.entity;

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
@Table(name = "proctor_events")
public class ProctorEventEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "attempt_id", nullable = false)
	private long attemptId;

	@Column(name = "event_type", nullable = false, length = 32)
	private String eventType;

	@Column(name = "client_event_id", length = 64)
	private String clientEventId;

	@Column(name = "observed_at")
	private Instant observedAt;

	@Column(name = "received_at", nullable = false)
	private Instant receivedAt;

	@Column(name = "duration_ms")
	private Long durationMs;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "signal_data", columnDefinition = "json")
	private String signalData;

	protected ProctorEventEntity() {
	}

	public ProctorEventEntity(long attemptId, String eventType, String clientEventId, Instant observedAt,
			Instant receivedAt, Long durationMs, String signalData) {
		this.attemptId = attemptId;
		this.eventType = eventType;
		this.clientEventId = clientEventId;
		this.observedAt = observedAt;
		this.receivedAt = receivedAt;
		this.durationMs = durationMs;
		this.signalData = signalData;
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

	public String getClientEventId() {
		return clientEventId;
	}

	public Instant getObservedAt() {
		return observedAt;
	}

	public Instant getReceivedAt() {
		return receivedAt;
	}

	public Long getDurationMs() {
		return durationMs;
	}

	public String getSignalData() {
		return signalData;
	}
}
