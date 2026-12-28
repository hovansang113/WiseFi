package com.wisefi.api.submission.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.wisefi.api.dashboard.service.TeacherDashboardService;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.AssignmentInfo;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.ProctorAlert;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.StatusCounts;
import com.wisefi.api.submission.dto.response.AssignmentSubmissionsResponse.SubmissionItem;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse.AssignmentItem;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse.ClassroomInfo;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse.Kpis;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse.Preview;
import com.wisefi.api.submission.dto.response.TeacherSubmissionsOverviewResponse.PreviewRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.AssignmentOverviewRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.ProctorEventRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.StatusCountsRow;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository.SubmissionRow;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TeacherSubmissionService {
	public static final String STATUS_ALL = "all";
	public static final String STATUS_AI_PROCESSING = "ai_processing";
	public static final String STATUS_PENDING_REVIEW = "pending_review";
	public static final String STATUS_APPROVED = "approved";
	public static final String STATUS_SENT = "sent";

	private static final int PREVIEW_LIMIT = 5;
	private static final Set<String> VALID_FILTERS = Set.of(
			STATUS_ALL, STATUS_AI_PROCESSING, STATUS_PENDING_REVIEW, STATUS_APPROVED, STATUS_SENT);

	private final TeacherSubmissionRepository repository;

	public TeacherSubmissionService(TeacherSubmissionRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public Optional<TeacherSubmissionsOverviewResponse> getClassOverview(long teacherId, long classId) {
		return repository.findClassroomForTeacher(teacherId, classId).map(classroom -> {
			List<AssignmentOverviewRow> rawAssignments = repository.findAssignmentsOverview(teacherId, classId);

			int openExamCount = 0;
			int activeExamSubmittedCount = 0;
			int publishedSubmissionCount = 0;
			for (AssignmentOverviewRow row : rawAssignments) {
				if ("exam".equals(row.mode()) && row.inProgressCount() > 0) {
					openExamCount++;
					activeExamSubmittedCount += row.submittedCount();
				}
				publishedSubmissionCount += row.sentCount();
			}

			List<AssignmentItem> assignments = rawAssignments.stream()
					.filter(row -> row.submittedCount() > 0)
					.map(row -> new AssignmentItem(
							row.id(),
							row.title(),
							row.mode(),
							resolveOverviewStatus(row),
							row.submittedCount(),
							classroom.studentCount(),
							row.aiProcessingCount(),
							row.pendingReviewCount(),
							row.approvedCount(),
							row.sentCount(),
							row.proctorWarningCount(),
							row.tabLeaveCount(),
							canRelease(row.submittedCount(), row.aiProcessingCount(), row.pendingReviewCount(), row.approvedCount())))
					.toList();

			Preview preview = assignments.isEmpty() ? null : buildPreview(assignments.getFirst());

			return new TeacherSubmissionsOverviewResponse(
					new ClassroomInfo(
							classroom.id(),
							TeacherDashboardService.extractCode(classroom.rawName(), classroom.id()),
							TeacherDashboardService.extractDisplayName(classroom.rawName()),
							classroom.studentCount()),
					new Kpis(openExamCount, activeExamSubmittedCount, publishedSubmissionCount),
					assignments,
					preview);
		});
	}

	@Transactional(readOnly = true)
	public Optional<AssignmentSubmissionsResponse> getAssignmentSubmissions(
			long teacherId, long classId, long assignmentId, String rawStatus) {
		String statusFilter = normalizeFilter(rawStatus);
		var classroomOpt = repository.findClassroomForTeacher(teacherId, classId);
		if (classroomOpt.isEmpty()) {
			return Optional.empty();
		}
		var assignmentOpt = repository.findAssignmentForTeacher(teacherId, classId, assignmentId);
		if (assignmentOpt.isEmpty()) {
			return Optional.empty();
		}

		var classroom = classroomOpt.get();
		var assignment = assignmentOpt.get();
		StatusCountsRow counts = repository.countSubmissionsByStatus(assignmentId);
		List<SubmissionRow> rows = repository.findSubmissions(assignmentId, statusFilter, null);
		Map<Long, List<ProctorEventRow>> eventsByAttempt = loadEventsByAttempt(rows);

		List<SubmissionItem> submissions = rows.stream()
				.map(row -> toSubmissionItem(row, eventsByAttempt.getOrDefault(row.attemptId(), List.of())))
				.toList();

		boolean canReleaseResults = canRelease(
				counts.all(), counts.aiProcessing(), counts.pendingReview(), counts.approved());
		boolean allSent = counts.all() > 0 && counts.sent() == counts.all();

		return Optional.of(new AssignmentSubmissionsResponse(
				new AssignmentSubmissionsResponse.ClassroomInfo(
						classroom.id(),
						TeacherDashboardService.extractCode(classroom.rawName(), classroom.id()),
						TeacherDashboardService.extractDisplayName(classroom.rawName()),
						classroom.studentCount()),
				new AssignmentInfo(
						assignment.id(),
						assignment.title(),
						assignment.mode(),
						assignment.durationSeconds(),
						assignment.assignedAt(),
						counts.all(),
						classroom.studentCount()),
				new StatusCounts(
						counts.all(), counts.aiProcessing(), counts.pendingReview(), counts.approved(), counts.sent()),
				canReleaseResults,
				allSent,
				submissions));
	}

	private Preview buildPreview(AssignmentItem topAssignment) {
		List<SubmissionRow> rows = repository.findSubmissions(topAssignment.id(), STATUS_ALL, PREVIEW_LIMIT);
		Map<Long, List<ProctorEventRow>> eventsByAttempt = loadEventsByAttempt(rows);
		List<PreviewRow> previewRows = rows.stream()
				.map(row -> {
					ProctorAlert alert = buildProctorAlert(row, eventsByAttempt.getOrDefault(row.attemptId(), List.of()));
					return new PreviewRow(
							row.attemptId(),
							row.studentName(),
							formatStudentCode(row.studentId()),
							row.submittedAt(),
							scaleScore(row.aiDraftScore()),
							resolveTeacherScore(row),
							row.reviewStatus(),
							alert.label());
				})
				.toList();
		return new Preview(topAssignment.id(), topAssignment.title(), previewRows);
	}

	private Map<Long, List<ProctorEventRow>> loadEventsByAttempt(List<SubmissionRow> rows) {
		List<Long> attemptIds = rows.stream().map(SubmissionRow::attemptId).toList();
		return repository.findProctorEventsByAttemptIds(attemptIds).stream()
				.collect(Collectors.groupingBy(ProctorEventRow::attemptId));
	}

	private static SubmissionItem toSubmissionItem(SubmissionRow row, List<ProctorEventRow> events) {
		return new SubmissionItem(
				row.attemptId(),
				row.studentId(),
				row.studentName(),
				formatStudentCode(row.studentId()),
				row.attemptStatus(),
				row.submittedAt(),
				row.deadlineAt(),
				row.reviewStatus(),
				scaleScore(row.aiDraftScore()),
				resolveTeacherScore(row),
				buildProctorAlert(row, events));
	}

	static ProctorAlert buildProctorAlert(SubmissionRow row, List<ProctorEventRow> events) {
		int tabLeaveCount = 0;
		long totalTabAwaySeconds = 0;
		int shareInterruptedCount = 0;
		Instant openHiddenAt = null;

		for (ProctorEventRow event : events) {
			Instant eventTime = event.observedAt() != null ? event.observedAt() : event.receivedAt();
			switch (event.eventType()) {
				case "tab_hidden" -> {
					tabLeaveCount++;
					if (openHiddenAt == null) {
						openHiddenAt = eventTime;
					}
				}
				case "tab_visible" -> {
					if (openHiddenAt != null && eventTime != null) {
						totalTabAwaySeconds += Math.max(0, Duration.between(openHiddenAt, eventTime).getSeconds());
						openHiddenAt = null;
					}
				}
				case "share_stopped", "share_interrupted" -> shareInterruptedCount++;
				default -> {
					// Ignore non-alert events such as share_granted.
				}
			}
		}
		if (openHiddenAt != null && row.submittedAt() != null && row.submittedAt().isAfter(openHiddenAt)) {
			totalTabAwaySeconds += Duration.between(openHiddenAt, row.submittedAt()).getSeconds();
		}

		int lateMinutes = 0;
		if (!"timed_out".equals(row.attemptStatus())
				&& row.submittedAt() != null
				&& row.deadlineAt() != null
				&& row.submittedAt().isAfter(row.deadlineAt())) {
			long lateSeconds = Duration.between(row.deadlineAt(), row.submittedAt()).getSeconds();
			if (lateSeconds >= 60) {
				lateMinutes = Math.toIntExact((lateSeconds + 59) / 60);
			}
		}

		int awaySeconds = Math.toIntExact(totalTabAwaySeconds);
		if (shareInterruptedCount > 0) {
			return new ProctorAlert("danger", "Mất chia sẻ màn hình", tabLeaveCount, awaySeconds, shareInterruptedCount, lateMinutes);
		}
		if (tabLeaveCount >= 2) {
			String label = awaySeconds > 0
					? "Rời tab " + tabLeaveCount + " lần (" + awaySeconds + "s)"
					: "Rời tab " + tabLeaveCount + " lần";
			return new ProctorAlert("danger", label, tabLeaveCount, awaySeconds, shareInterruptedCount, lateMinutes);
		}
		if (tabLeaveCount == 1) {
			String label = awaySeconds > 0 ? "Rời tab " + awaySeconds + " giây" : "Rời tab 1 lần";
			return new ProctorAlert("warning", label, tabLeaveCount, awaySeconds, shareInterruptedCount, lateMinutes);
		}
		if (lateMinutes > 0) {
			return new ProctorAlert("warning", "Nộp trễ " + lateMinutes + " phút", tabLeaveCount, awaySeconds, shareInterruptedCount, lateMinutes);
		}
		return new ProctorAlert("normal", "Bình thường", 0, 0, 0, 0);
	}

	static boolean canRelease(int totalCount, int aiProcessingCount, int pendingReviewCount, int approvedCount) {
		return totalCount > 0 && aiProcessingCount == 0 && pendingReviewCount == 0 && approvedCount > 0;
	}

	private static String resolveOverviewStatus(AssignmentOverviewRow row) {
		if ("exam".equals(row.mode()) && row.inProgressCount() > 0) {
			return "in_progress";
		}
		if (row.pendingReviewCount() > 0) {
			return STATUS_PENDING_REVIEW;
		}
		if (row.aiProcessingCount() > 0) {
			return STATUS_AI_PROCESSING;
		}
		if (row.approvedCount() > 0) {
			return STATUS_APPROVED;
		}
		if (row.sentCount() > 0) {
			return STATUS_SENT;
		}
		return "assigned";
	}

	private static String normalizeFilter(String rawStatus) {
		String normalized = rawStatus == null || rawStatus.isBlank() ? STATUS_ALL : rawStatus.trim();
		if (!VALID_FILTERS.contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid submission status filter.");
		}
		return normalized;
	}

	private static BigDecimal resolveTeacherScore(SubmissionRow row) {
		if (row.teacherScore() != null) {
			return scaleScore(row.teacherScore());
		}
		if (STATUS_APPROVED.equals(row.reviewStatus()) || STATUS_SENT.equals(row.reviewStatus())) {
			return scaleScore(row.fallbackScore());
		}
		return null;
	}

	private static BigDecimal scaleScore(BigDecimal score) {
		return score == null ? null : score.setScale(1, RoundingMode.HALF_UP);
	}

	private static String formatStudentCode(long studentId) {
		return "HV-" + String.format("%03d", studentId);
	}
}
