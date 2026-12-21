package com.wisefi.api.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.dashboard.TeacherDashboardRepository.AssignmentMetricsRow;
import com.wisefi.api.dashboard.TeacherDashboardRepository.ClassroomMetricsRow;
import com.wisefi.api.dashboard.TeacherDashboardRepository.RecentAssignmentRow;
import com.wisefi.api.dashboard.dto.AssignmentSummary;
import com.wisefi.api.dashboard.dto.ClassDetailResponse;
import com.wisefi.api.dashboard.dto.ClassroomSummary;
import com.wisefi.api.dashboard.dto.QuickStats;
import com.wisefi.api.dashboard.dto.RecentAssignment;
import com.wisefi.api.dashboard.dto.TeacherDashboardResponse;
import com.wisefi.api.dashboard.dto.TeacherSummary;
import com.wisefi.api.user.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class TeacherDashboardService {
	private static final int RECENT_ASSIGNMENTS_LIMIT = 5;

	private final UserRepository users;
	private final TeacherDashboardRepository repository;

	public TeacherDashboardService(UserRepository users, TeacherDashboardRepository repository) {
		this.users = users;
		this.repository = repository;
	}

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
							.findRecentAssignmentsByTeacherId(teacherId, RECENT_ASSIGNMENTS_LIMIT).stream()
							.map(TeacherDashboardService::toRecentAssignment)
							.toList();

					int totalStudents = classes.stream().mapToInt(ClassroomSummary::studentCount).sum();
					int totalPending = classes.stream().mapToInt(ClassroomSummary::pendingReviewCount).sum();
					int totalPublished = classes.stream().mapToInt(ClassroomSummary::publishedCount).sum();
					var stats = new QuickStats(classes.size(), totalStudents, totalPending, totalPublished);

					return new TeacherDashboardResponse(teacher, stats, recentAssignments, classes);
				});
	}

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
				row.studentCount(),
				row.pendingReviewCount(),
				row.activeExamCount(),
				scaleScore(row.averageScore()),
				row.publishedCount(),
				false
		);
	}

	private static RecentAssignment toRecentAssignment(RecentAssignmentRow row) {
		String status = resolveAssignmentStatus(
				row.mode(), row.inProgressCount(), row.pendingReviewCount(), row.submittedCount());
		return new RecentAssignment(
				row.id(),
				row.classroomId(),
				extractCode(row.classroomRawName(), row.classroomId()),
				row.title(),
				row.mode(),
				row.submittedCount(),
				row.studentCount(),
				row.pendingReviewCount(),
				status,
				row.assignedAt()
		);
	}

	private static AssignmentSummary toAssignmentSummary(AssignmentMetricsRow row, int studentCount) {
		String status = resolveAssignmentStatus(
				row.mode(), row.inProgressCount(), row.pendingReviewCount(), row.submittedCount());
		return new AssignmentSummary(
				row.id(),
				row.classroomId(),
				row.title(),
				row.mode(),
				row.durationSeconds(),
				row.submittedCount(),
				studentCount,
				row.pendingReviewCount(),
				row.readyCount(),
				row.proctorWarningCount(),
				row.tabLeaveCount(),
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

	private static BigDecimal scaleScore(BigDecimal score) {
		return score == null ? null : score.setScale(1, RoundingMode.HALF_UP);
	}
}
