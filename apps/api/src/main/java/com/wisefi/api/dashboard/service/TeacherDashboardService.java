package com.wisefi.api.dashboard.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.dashboard.dto.response.AssignmentSummary;
import com.wisefi.api.dashboard.dto.response.ClassDetailResponse;
import com.wisefi.api.dashboard.dto.response.ClassroomSummary;
import com.wisefi.api.dashboard.dto.response.QuickStats;
import com.wisefi.api.dashboard.dto.response.RecentAssignment;
import com.wisefi.api.dashboard.dto.response.TeacherDashboardResponse;
import com.wisefi.api.dashboard.dto.response.TeacherSummary;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository.AssignmentMetricsRow;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository.ClassroomMetricsRow;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository.RecentAssignmentRow;
import com.wisefi.api.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherDashboardService {
	private static final int RECENT_ASSIGNMENTS_LIMIT = 5;

	private final UserRepository users;
	private final TeacherDashboardRepository repository;

	public TeacherDashboardService(UserRepository users, TeacherDashboardRepository repository) {
		this.users = users;
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public Optional<TeacherDashboardResponse> getDashboard(long teacherId) {
		return users.findById(teacherId)
				.filter(user -> "teacher".equals(user.getRole()) && "active".equals(user.getStatus()))
				.map(user -> {
					var teacher = new TeacherSummary(
							user.getId(),
							user.getFullName(),
							user.getEmail(),
							buildInitials(user.getFullName())
					);
					List<ClassroomSummary> classes = repository.findClassroomsByTeacherId(teacherId).stream()
							.map(TeacherDashboardService::toClassroomSummary)
							.toList();
					List<RecentAssignment> recentAssignments = repository
							.findRecentAssignmentsByTeacherId(teacherId, PageRequest.of(0, RECENT_ASSIGNMENTS_LIMIT))
							.stream()
							.map(TeacherDashboardService::toRecentAssignment)
							.toList();

					int totalStudents = classes.stream().mapToInt(ClassroomSummary::studentCount).sum();
					int totalPending = classes.stream().mapToInt(ClassroomSummary::pendingReviewCount).sum();
					int totalPublished = classes.stream().mapToInt(ClassroomSummary::publishedCount).sum();
					var stats = new QuickStats(classes.size(), totalStudents, totalPending, totalPublished);

					return new TeacherDashboardResponse(teacher, stats, recentAssignments, classes);
				});
	}

	@Transactional(readOnly = true)
	public Optional<ClassDetailResponse> getClassDetail(long teacherId, long classId) {
		return repository.findClassroomByIdAndTeacherId(classId, teacherId)
				.map(row -> {
					ClassroomSummary classroom = toClassroomSummary(row);
					List<AssignmentSummary> assignments = repository.findAssignmentsByClassroomId(classId).stream()
							.map(assignment -> toAssignmentSummary(assignment, classroom.studentCount()))
							.toList();
					return new ClassDetailResponse(classroom, assignments);
				});
	}

	private static ClassroomSummary toClassroomSummary(ClassroomMetricsRow row) {
		return new ClassroomSummary(
				row.id(),
				extractCode(row.rawName(), row.id()),
				extractDisplayName(row.rawName()),
				Math.toIntExact(row.studentCount()),
				Math.toIntExact(row.pendingReviewCount()),
				Math.toIntExact(row.activeExamCount()),
				scaleScore(row.averageScore()),
				Math.toIntExact(row.publishedCount()),
				false
		);
	}

	private static RecentAssignment toRecentAssignment(RecentAssignmentRow row) {
		int submittedCount = Math.toIntExact(row.submittedCount());
		int pendingReviewCount = Math.toIntExact(row.pendingReviewCount());
		int inProgressCount = Math.toIntExact(row.inProgressCount());
		String status = resolveAssignmentStatus(row.mode(), inProgressCount, pendingReviewCount, submittedCount);
		return new RecentAssignment(
				row.id(),
				row.classroomId(),
				extractCode(row.classroomRawName(), row.classroomId()),
				row.title(),
				row.mode(),
				submittedCount,
				Math.toIntExact(row.studentCount()),
				pendingReviewCount,
				status,
				row.assignedAt()
		);
	}

	private static AssignmentSummary toAssignmentSummary(AssignmentMetricsRow row, int studentCount) {
		int submittedCount = Math.toIntExact(row.submittedCount());
		int pendingReviewCount = Math.toIntExact(row.pendingReviewCount());
		int inProgressCount = Math.toIntExact(row.inProgressCount());
		String status = resolveAssignmentStatus(row.mode(), inProgressCount, pendingReviewCount, submittedCount);
		return new AssignmentSummary(
				row.id(),
				row.classroomId(),
				row.title(),
				row.mode(),
				row.durationSeconds(),
				submittedCount,
				studentCount,
				pendingReviewCount,
				Math.toIntExact(row.readyCount()),
				Math.toIntExact(row.proctorWarningCount()),
				Math.toIntExact(row.tabLeaveCount()),
				scaleScore(row.averageScore()),
				status,
				row.assignedAt()
		);
	}

	static String resolveAssignmentStatus(String mode, int inProgressCount, int pendingReviewCount, int submittedCount) {
		if ("exam".equals(mode) && inProgressCount > 0) {
			return "in_progress";
		}
		if (pendingReviewCount > 0) {
			return "pending_review";
		}
		if (submittedCount > 0) {
			return "published";
		}
		return "assigned";
	}

	static String extractCode(String rawName, long id) {
		if (rawName != null) {
			int sep = rawName.indexOf("·");
			if (sep > 0) {
				String prefix = rawName.substring(0, sep).trim();
				if (!prefix.isEmpty() && prefix.length() <= 16) {
					return prefix;
				}
			}
			String trimmed = rawName.trim();
			if (!trimmed.isEmpty() && trimmed.length() <= 12 && !trimmed.contains(" ")) {
				return trimmed.toUpperCase();
			}
		}
		return "CLS-" + id;
	}

	static String extractDisplayName(String rawName) {
		if (rawName == null || rawName.isBlank()) {
			return "Untitled Class";
		}
		int sep = rawName.indexOf("·");
		if (sep > 0 && sep + 1 < rawName.length()) {
			String rest = rawName.substring(sep + 1).trim();
			if (!rest.isEmpty()) {
				return rest;
			}
		}
		return rawName.trim();
	}

	static String buildInitials(String fullName) {
		if (fullName == null || fullName.isBlank()) {
			return "GV";
		}
		String[] parts = fullName.trim().split("\\s+");
		if (parts.length == 1) {
			String word = parts[0];
			String caps = word.chars()
					.filter(Character::isUpperCase)
					.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
					.toString();
			if (caps.length() >= 2) {
				return caps.substring(0, 2);
			}
			return word.substring(0, Math.min(2, word.length())).toUpperCase();
		}
		return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
	}

	private static BigDecimal scaleScore(Double score) {
		return score == null ? null : BigDecimal.valueOf(score).setScale(1, RoundingMode.HALF_UP);
	}
}
