package com.wisefi.api.class_management.dto.response;

public record JoinedClassroomResponse(
		long id,
		String code,
		String name,
		String teacherName
) {
}
