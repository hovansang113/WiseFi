package com.wisefi.api.assignment.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "assignments")
public class AssignmentEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "classroom_id", nullable = false)
	private long classroomId;

	@Column(name = "exam_version_id", nullable = false)
	private long examVersionId;

	@Column(nullable = false, length = 32)
	private String mode;

	@Column(name = "duration_seconds")
	private Integer durationSeconds;

	@Column(name = "monitor_tab", nullable = false)
	private boolean monitorTab;

	@Column(name = "recording_required", nullable = false)
	private boolean recordingRequired;

	@Column(name = "monitor_camera", nullable = false)
	private boolean monitorCamera;

	@Column(name = "monitor_fullscreen", nullable = false)
	private boolean monitorFullscreen;

	@Column(name = "is_active", nullable = false)
	private boolean active = true;

	@Column(name = "due_at")
	private Instant dueAt;

	@Column(name = "rubric_code", nullable = false, length = 32)
	private String rubric;

	@Column(name = "assigned_at", nullable = false, insertable = false, updatable = false)
	private Instant assignedAt;

	protected AssignmentEntity() {
	}

	public AssignmentEntity(long classroomId, long examVersionId, long assignedBy, String mode,
			Integer durationSeconds, boolean monitorTab, boolean recordingRequired, boolean monitorCamera,
			boolean monitorFullscreen, Instant dueAt, String rubric) {
		this.classroomId = classroomId;
		this.examVersionId = examVersionId;
		this.assignedBy = assignedBy;
		this.mode = mode;
		this.durationSeconds = durationSeconds;
		this.monitorTab = monitorTab;
		this.recordingRequired = recordingRequired;
		this.monitorCamera = monitorCamera;
		this.monitorFullscreen = monitorFullscreen;
		this.dueAt = dueAt;
		this.rubric = rubric;
	}

	@Column(name = "assigned_by", nullable = false)
	private long assignedBy;

	public Long getId() {
		return id;
	}

	public long getClassroomId() {
		return classroomId;
	}

	public long getExamVersionId() {
		return examVersionId;
	}

	public String getMode() {
		return mode;
	}

	public Integer getDurationSeconds() {
		return durationSeconds;
	}

	public boolean isMonitorTab() {
		return monitorTab;
	}

	public boolean isRecordingRequired() {
		return recordingRequired;
	}

	public boolean isMonitorCamera() {
		return monitorCamera;
	}

	public boolean isMonitorFullscreen() {
		return monitorFullscreen;
	}

	public boolean isActive() {
		return active;
	}

	public void updateManagement(boolean monitorTab, boolean monitorCamera, boolean monitorFullscreen, boolean active) {
		this.monitorTab = monitorTab;
		this.monitorCamera = monitorCamera;
		this.recordingRequired = monitorCamera;
		this.monitorFullscreen = monitorFullscreen;
		this.active = active;
	}

	public Instant getDueAt() {
		return dueAt;
	}

	public String getRubric() {
		return rubric;
	}

	public Instant getAssignedAt() {
		return assignedAt;
	}
}
