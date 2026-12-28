package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TeacherSubmissionsOverviewResponse(
		ClassroomInfo classroom,
		Kpis kpis,
		List<AssignmentItem> assignments,
		Preview preview
) {
	public record ClassroomInfo(
			long id,
			String displayCode,
			String name,
			int studentCount
	) {
	}

	public record Kpis(
			int openExamCount,
			int activeExamSubmittedCount,
			int publishedSubmissionCount
	) {
	}

	public record AssignmentItem(
			long id,
			String title,
			String mode,
			String status,
			int submittedCount,
			int studentCount,
			int aiProcessingCount,
			int pendingReviewCount,
			int approvedCount,
			int sentCount,
			int proctorWarningCount,
			int tabLeaveCount,
			boolean canReleaseResults
	) {
	}

	public record Preview(
			long assignmentId,
			String assignmentTitle,
			List<PreviewRow> rows
	) {
	}

	public record PreviewRow(
			long attemptId,
			String studentName,
			String studentDisplayCode,
			Instant submittedAt,
			BigDecimal aiDraftScore,
			BigDecimal teacherScore,
			String reviewStatus,
			String proctorLabel
	) {
	}
}
