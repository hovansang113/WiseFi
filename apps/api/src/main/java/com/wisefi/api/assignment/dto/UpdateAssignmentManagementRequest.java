package com.wisefi.api.assignment.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateAssignmentManagementRequest(
		@NotNull Boolean monitorTab,
		@NotNull Boolean monitorCamera,
		@NotNull Boolean monitorFullscreen,
		@NotNull Boolean active
) {
}
