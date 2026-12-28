package com.wisefi.api.proctor.dto;

import java.util.List;

public record TeacherProctorEventSummary(long totalEventCount, long totalEvidenceCount,
		List<TeacherProctorEventCount> eventCounts) {
}
