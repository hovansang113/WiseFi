package com.wisefi.api.dashboard.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.dashboard.dto.response.AssignmentSummary;
import com.wisefi.api.dashboard.dto.response.ClassDetailResponse;
import com.wisefi.api.dashboard.dto.response.ClassroomInfo;
import com.wisefi.api.dashboard.dto.response.InviteQrResponse;
import com.wisefi.api.dashboard.dto.response.DashboardClassroomSummary;
import com.wisefi.api.dashboard.dto.response.QuickStats;
import com.wisefi.api.dashboard.dto.response.RecentAssignment;
import com.wisefi.api.dashboard.dto.response.TeacherDashboardResponse;
import com.wisefi.api.dashboard.dto.response.TeacherDashboardClassSummary;
import com.wisefi.api.dashboard.dto.response.TeacherSummary;
import com.wisefi.api.dashboard.repository.TeacherDashboardRepository;
import com.wisefi.api.class_management.service.ClassroomService;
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
	private final ClassroomService classrooms;

	public TeacherDashboardService(UserRepository users, TeacherDashboardRepository repository, ClassroomService classrooms) {
		this.users = users;
		this.repository = repository;
		this.classrooms = classrooms;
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
					List<TeacherDashboardClassSummary> classes = repository.findClassroomsByTeacherId(teacherId).stream()
							.map(TeacherDashboardService::toTeacherDashboardClassSummary)
							.toList();
					List<RecentAssignment> recentAssignments = repository
							.findRecentAssignmentsByTeacherId(teacherId, PageRequest.of(0, RECENT_ASSIGNMENTS_LIMIT))
							.stream()
							.map(TeacherDashboardService::toRecentAssignment)
							.toList();

					var activeClasses = classes.stream().filter(classroom -> !classroom.archived()).toList();
					int totalPending = activeClasses.stream().mapToInt(TeacherDashboardClassSummary::pendingReviewCount).sum();
					int totalGraded = activeClasses.stream().mapToInt(TeacherDashboardClassSummary::gradedAssignmentCount).sum();
					var stats = new QuickStats(activeClasses.size(), totalPending, totalGraded);

					return new TeacherDashboardResponse(teacher, stats, recentAssignments, classes);
				});
	}

	@Transactional
	public Optional<ClassDetailResponse> getClassDetail(long teacherId, long classId) {
		return repository.findClassroomByIdAndTeacherId(classId, teacherId)
				.map(row -> {
					DashboardClassroomSummary classroom = toClassroomSummary(row);
					List<AssignmentSummary> assignments = repository.findAssignmentsByClassroomId(classId).stream()
							.map(assignment -> toAssignmentSummary(assignment, classroom.studentCount()))
							.toList();
					var invite = classrooms.ensureInvite(teacherId, classId);
					var classInfo = new ClassroomInfo(
							invite.subjectLevel(), invite.academicYear(), invite.term(),
							invite.joinCode(), invite.inviteUrl(), invite.replacedLegacyCode());
					return new ClassDetailResponse(classroom, assignments, classInfo,
							repository.findStudentsByClassroomId(classId));
				});
	}

	@Transactional
	public Optional<InviteQrResponse> getClassInviteQr(long teacherId, long classId) {
		if (repository.findClassroomByIdAndTeacherId(classId, teacherId).isEmpty()) return Optional.empty();
		String qrCodeDataUri = classrooms.generateInviteQr(teacherId, classId);
		return Optional.ofNullable(qrCodeDataUri).map(InviteQrResponse::new);
	}

	private static DashboardClassroomSummary toClassroomSummary(ClassroomMetricsRow row) {
		return new DashboardClassroomSummary(
				row.id(),
				extractCode(row.rawName(), row.id()),
				extractDisplayName(row.rawName()),
				Math.toIntExact(row.studentCount()),
				Math.toIntExact(row.pendingReviewCount()),
				Math.toIntExact(row.activeExamCount()),
				scaleScore(row.averageScore()),
				Math.toIntExact(row.gradedAssignmentCount()),
				row.archivedAt() != null
		);
	}

	private static TeacherDashboardClassSummary toTeacherDashboardClassSummary(ClassroomMetricsRow row) {
		return new TeacherDashboardClassSummary(
				row.id(),
				extractCode(row.rawName(), row.id()),
				extractDisplayName(row.rawName()),
				Math.toIntExact(row.pendingReviewCount()),
				Math.toIntExact(row.activeExamCount()),
				scaleScore(row.averageScore()),
				Math.toIntExact(row.gradedAssignmentCount()),
				row.archivedAt() != null
		);
	}

	private static RecentAssignment toRecentAssignment(RecentAssignmentRow row) {
		int submittedCount = Math.toIntExact(row.submittedCount());
		int pendingReviewCount = Math.toIntExact(row.pendingReviewCount());
		int inProgressCount = Math.toIntExact(row.inProgressCount());
		int readyCount = Math.toIntExact(row.readyCount());
		String status = resolveAssignmentStatus(row.mode(), inProgressCount, pendingReviewCount, submittedCount, readyCount);
		return new RecentAssignment(
				row.id(),
				row.classroomId(),
				extractCode(row.classroomRawName(), row.classroomId()),
				row.title(),
				row.mode(),
				pendingReviewCount,
				status,
				row.assignedAt()
		);
	}

	private static AssignmentSummary toAssignmentSummary(AssignmentMetricsRow row, int studentCount) {
		int submittedCount = Math.toIntExact(row.submittedCount());
		int pendingReviewCount = Math.toIntExact(row.pendingReviewCount());
		int inProgressCount = Math.toIntExact(row.inProgressCount());
		int readyCount = Math.toIntExact(row.readyCount());
		String status = row.active()
				? resolveAssignmentStatus(row.mode(), inProgressCount, pendingReviewCount, submittedCount, readyCount)
				: "withdrawn";
		return new AssignmentSummary(
				row.id(),
				row.classroomId(),
				row.title(),
				row.mode(),
				row.durationSeconds(),
				submittedCount,
				studentCount,
				pendingReviewCount,
				readyCount,
				Math.toIntExact(row.proctorWarningCount()),
				Math.toIntExact(row.tabLeaveCount()),
				scaleScore(row.averageScore()),
				status,
				row.assignedAt(),
				row.monitorTab(),
				row.monitorCamera(),
				row.monitorFullscreen(),
				row.active(),
				row.startedAttemptCount()
		);
	}

	static String resolveAssignmentStatus(
			String mode, int inProgressCount, int pendingReviewCount, int submittedCount, int readyCount) {
		if ("exam".equals(mode) && inProgressCount > 0) {
			return "in_progress";
		}
		if (pendingReviewCount > 0) {
			return "pending_review";
		}
		if (readyCount > 0) {
			return "graded";
		}
		if (submittedCount > 0) {
			return "grading_failed";
		}
		return "assigned";
	}

	public static String extractCode(String rawName, long id) {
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

	public static String extractDisplayName(String rawName) {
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
