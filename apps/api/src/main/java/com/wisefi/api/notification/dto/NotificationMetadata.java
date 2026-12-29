package com.wisefi.api.notification.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationMetadata(
		String teacherName,
		String assignmentName,
		Integer submissionCount,
		Long assignmentId,
		Long submissionId,
		Long classroomId,
		String classroomCode,
		Instant dueAt
) {
}
