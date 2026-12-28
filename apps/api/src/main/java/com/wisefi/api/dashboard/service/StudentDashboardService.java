package com.wisefi.api.dashboard.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import com.wisefi.api.attempt.service.AttemptFinalizationService;
import com.wisefi.api.dashboard.dto.response.StudentAssignmentItem;
import com.wisefi.api.dashboard.dto.response.StudentClassDetailResponse;
import com.wisefi.api.dashboard.dto.response.StudentClassroomSummary;
import com.wisefi.api.dashboard.dto.response.StudentDashboardResponse;
import com.wisefi.api.dashboard.dto.response.StudentSummary;
import com.wisefi.api.dashboard.repository.StudentDashboardRepository;
import com.wisefi.api.dashboard.repository.StudentDashboardRepository.StudentAssignmentRow;
import com.wisefi.api.dashboard.repository.StudentDashboardRepository.StudentClassroomRow;
import com.wisefi.api.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentDashboardService {
	private final UserRepository users;
	private final StudentDashboardRepository repository;
	private final AttemptFinalizationService finalizationService;

	public StudentDashboardService(UserRepository users, StudentDashboardRepository repository) {
		this(users, repository, null);
	}

	@org.springframework.beans.factory.annotation.Autowired
	public StudentDashboardService(
			UserRepository users,
			StudentDashboardRepository repository,
			AttemptFinalizationService finalizationService) {
		this.users = users;
		this.repository = repository;
		this.finalizationService = finalizationService;
	}

	@Transactional(readOnly = true)
	public Optional<StudentDashboardResponse> getDashboard(long studentId) {
		if (finalizationService != null) {
			finalizationService.finalizeExpiredForStudent(studentId);
		}
		return findActiveStudent(studentId)
				.map(user -> {
					var student = new StudentSummary(
							user.getId(),
							user.getFullName(),
							user.getEmail(),
							TeacherDashboardService.buildInitials(user.getFullName())
					);
					List<StudentClassroomRow> classroomRows = repository.findEnrolledClassrooms(studentId);
					if (classroomRows.isEmpty()) {
						return new StudentDashboardResponse(student, List.of(), List.of());
					}

					List<StudentAssignmentItem> assignments = repository.findAllAssignmentsForStudent(studentId).stream()
							.map(StudentDashboardService::toAssignmentItem)
							.toList();
					Map<Long, List<StudentAssignmentItem>> byClass = assignments.stream()
							.collect(Collectors.groupingBy(StudentAssignmentItem::classroomId));

					List<StudentClassroomSummary> classes = classroomRows.stream()
							.map(row -> toClassroomSummary(row, byClass.getOrDefault(row.getId(), List.of())))
							.toList();

					return new StudentDashboardResponse(student, classes, assignments);
				});
	}

	@Transactional(readOnly = true)
	public Optional<StudentClassDetailResponse> getClassDetail(long studentId, long classId) {
		if (finalizationService != null) {
			finalizationService.finalizeExpiredForStudent(studentId);
		}
		return findActiveStudent(studentId)
				.flatMap(student -> repository.findEnrolledClassroom(studentId, classId))
				.map(row -> {
					List<StudentAssignmentItem> assignments = repository
							.findAssignmentsForStudentInClass(studentId, classId)
							.stream()
							.map(StudentDashboardService::toAssignmentItem)
							.toList();
					return new StudentClassDetailResponse(toClassroomSummary(row, assignments), assignments);
				});
	}

	private Optional<com.wisefi.api.user.entity.UserEntity> findActiveStudent(long studentId) {
		return users.findById(studentId)
				.filter(user -> "student".equals(user.getRole()) && "active".equals(user.getStatus()));
	}

	private static StudentClassroomSummary toClassroomSummary(
			StudentClassroomRow row, List<StudentAssignmentItem> items) {
		int pending = (int) items.stream()
				.filter(item -> "not_started".equals(item.status()) || "in_progress".equals(item.status()))
				.count();
		List<BigDecimal> scores = items.stream()
				.map(StudentAssignmentItem::score)
				.filter(Objects::nonNull)
				.toList();
		BigDecimal avgScore = null;
		if (!scores.isEmpty()) {
			BigDecimal sum = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
			avgScore = sum.divide(BigDecimal.valueOf(scores.size()), 1, RoundingMode.HALF_UP);
		}
		boolean hasNew = items.stream()
				.anyMatch(item -> "not_started".equals(item.status()) || "results_available".equals(item.status()));

		return new StudentClassroomSummary(
				row.getId(),
				TeacherDashboardService.extractCode(row.getRawName(), row.getId()),
				TeacherDashboardService.extractDisplayName(row.getRawName()),
				row.getTeacherName(),
				items.size(),
				pending,
				avgScore,
				hasNew
		);
	}

	private static StudentAssignmentItem toAssignmentItem(StudentAssignmentRow row) {
		String status = resolveStatus(row.getAttemptStatus(), row.getGradingStatus());
		BigDecimal score = "results_available".equals(status) && row.getScore() != null
				? row.getScore().setScale(1, RoundingMode.HALF_UP)
				: null;

		return new StudentAssignmentItem(
				row.getId(),
				row.getClassroomId(),
				TeacherDashboardService.extractCode(row.getClassroomRawName(), row.getClassroomId()),
				TeacherDashboardService.extractDisplayName(row.getClassroomRawName()),
				row.getTitle(),
				row.getMode(),
				row.getDurationSeconds(),
				status,
				row.getAttemptId(),
				score,
				row.getAssignedAt(),
				row.getDueAt(),
				row.getMonitorTab(),
				row.getRecordingRequired(),
				row.getMonitorCamera(),
				row.getMonitorFullscreen()
		);
	}

	static String resolveStatus(String attemptStatus, String gradingStatus) {
		if ("ready".equals(gradingStatus)) {
			return "results_available";
		}
		if (attemptStatus == null || "awaiting_permission".equals(attemptStatus)) {
			return "not_started";
		}
		if ("in_progress".equals(attemptStatus)) {
			return "in_progress";
		}
		if ("submitted".equals(attemptStatus) || "timed_out".equals(attemptStatus)) {
			return "submitted";
		}
		// Any unexpected non-null attempt status defaults to submitted (read-only) rather than not_started.
		return "submitted";
	}
}
