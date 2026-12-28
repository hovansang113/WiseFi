package com.wisefi.api.proctor.dto;

import java.time.Instant;

public interface TeacherProctorStudentStatusRow {
	long getStudentId();
	String getStudentName();
	Long getAttemptId();
	String getAttemptStatus();
	String getCameraStatus();
	long getAnomalyCount();
	Instant getLatestEventAt();
}
