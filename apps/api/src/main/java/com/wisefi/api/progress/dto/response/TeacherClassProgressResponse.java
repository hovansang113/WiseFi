package com.wisefi.api.progress.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TeacherClassProgressResponse(
		ClassroomInfo classroom,
		Kpis kpis,
		List<AssignmentTrendItem> assignments,
		SelectedAssignment selectedAssignment,
		List<StudentProgressItem> students
) {
	public record ClassroomInfo(
			long id,
			String displayCode,
			String name,
			int studentCount
	) {
	}

	public record Kpis(
			BigDecimal classAverageScore,
			int strugglingStudentCount,
			int publishedAssignmentCount
	) {
	}

	public record AssignmentTrendItem(
			long id,
			String title,
			String mode,
			Instant assignedAt,
			int gradedCount,
			BigDecimal averageScore,
			boolean aiDraftAverage,
			BigDecimal scoreDelta
	) {
	}

	public record SelectedAssignment(
			long id,
			String title,
			String mode,
			int totalStudents,
			int strugglingCount
	) {
	}

	public record ComponentScore(
			String label,
			int correct,
			int total
	) {
	}

	public record StudentProgressItem(
			long studentId,
			String studentName,
			String studentDisplayCode,
			String submissionStatus,
			BigDecimal totalScore,
			BigDecimal scoreDelta,
			List<ComponentScore> componentScores,
			String viewedStatus,
			Instant resultsViewedAt,
			List<String> weakTopics,
			int weakTopicCount,
			int completedWeakTopicCount,
			int selfPracticeCorrectCount,
			int selfPracticeTotalCount,
			boolean needsSupport
	) {
	}
}
