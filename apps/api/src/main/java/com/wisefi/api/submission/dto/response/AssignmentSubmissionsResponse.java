package com.wisefi.api.submission.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AssignmentSubmissionsResponse(
		ClassroomInfo classroom,
		AssignmentInfo assignment,
		StatusCounts counts,
		boolean canReleaseResults,
		boolean allSent,
		List<SubmissionItem> submissions
) {
	public record ClassroomInfo(
			long id,
			String displayCode,
			String name,
			int studentCount
	) {
	}

	public record AssignmentInfo(
			long id,
			String title,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			int submittedCount,
			int studentCount
	) {
	}

	public record StatusCounts(
			int all,
			int aiProcessing,
			int pendingReview,
			int approved,
			int sent,
			int flaggedForReview
	) {
		public StatusCounts(int all, int aiProcessing, int pendingReview, int approved, int sent) { this(all,aiProcessing,pendingReview,approved,sent,0); }
	}

	public record SubmissionItem(
			long attemptId,
			long studentId,
			String studentName,
			String studentDisplayCode,
			String attemptStatus,
			Instant submittedAt,
			Instant deadlineAt,
			String reviewStatus,
			BigDecimal aiDraftScore,
			BigDecimal teacherScore,
			ProctorAlert proctorAlert
	) {
	}

	public record ProctorAlert(
			String level,
			String label,
			int tabLeaveCount,
			int totalTabAwaySeconds,
			int shareInterruptedCount,
			int lateMinutes,
			int count
	) {
		public ProctorAlert(String level,String label,int tabLeaveCount,int totalTabAwaySeconds,int shareInterruptedCount,int lateMinutes) {
			this(level,label,tabLeaveCount,totalTabAwaySeconds,shareInterruptedCount,lateMinutes,tabLeaveCount+shareInterruptedCount);
		}
		public ProctorAlert withCount(int value) {
			return new ProctorAlert(value>0 && "normal".equals(level)?"warning":level,value>0 && "normal".equals(level)?value+" cảnh báo giám sát":label,tabLeaveCount,totalTabAwaySeconds,shareInterruptedCount,lateMinutes,value);
		}
	}
}
