package com.wisefi.api.attempt.service;

import java.time.Instant;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import com.wisefi.api.class_management.repository.ClassroomMemberRepository;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.exam.entity.ExamVersionEntity;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AttemptListeningService {
	private final AssignmentRepository assignments;
	private final AttemptRepository attempts;
	private final ClassroomMemberRepository members;
	private final ClassroomRepository classrooms;
	private final UserRepository users;
	private final ExamVersionRepository versions;

	public AttemptListeningService(AssignmentRepository assignments, AttemptRepository attempts,
			ClassroomMemberRepository members, ClassroomRepository classrooms, UserRepository users,
			ExamVersionRepository versions) {
		this.assignments = assignments;
		this.attempts = attempts;
		this.members = members;
		this.classrooms = classrooms;
		this.users = users;
		this.versions = versions;
	}

	@Transactional(readOnly = true)
	public ListeningStatus status(long studentId, long assignmentId) {
		var assignment = availableAssignment(studentId, assignmentId);
		var version = listeningVersion(assignment);
		int used = attempts.findByAssignmentIdAndStudentId(assignmentId, studentId)
				.map(AttemptEntity::getListeningPlaysUsed).orElse(0);
		return new ListeningStatus(version.getListeningMaxPlays(), Math.max(0, version.getListeningMaxPlays() - used));
	}

	@Transactional
	public Playback play(long studentId, long assignmentId) {
		var assignment = availableAssignment(studentId, assignmentId);
		var attempt = attempts.findWithLockByAssignmentIdAndStudentId(assignmentId, studentId)
				.orElseThrow(AttemptListeningService::closed);
		Instant now = Instant.now();
		if (!"in_progress".equals(attempt.getStatus()) || attempt.isExpired(now)
				|| (attempt.getRemainingSeconds() != null && attempt.getRemainingSeconds() <= 0)
				|| (assignment.getDueAt() != null && !now.isBefore(assignment.getDueAt()))) {
			throw closed();
		}
		var version = listeningVersion(assignment);
		if (attempt.getListeningPlaysUsed() >= version.getListeningMaxPlays()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Bạn đã dùng hết lượt nghe.");
		}
		byte[] bytes = versions.findListeningBytes(version.getId());
		attempts.consumeListeningPlay(attempt.getId());
		return new Playback(version.getListeningContentType(), bytes,
				version.getListeningMaxPlays() - attempt.getListeningPlaysUsed() - 1);
	}

	private ExamVersionEntity listeningVersion(AssignmentEntity assignment) {
		return versions.findById(assignment.getExamVersionId())
				.filter(version -> version.getApprovedAt() != null && version.getListeningMaxPlays() != null)
				.orElseThrow(AttemptListeningService::notFound);
	}

	private AssignmentEntity availableAssignment(long studentId, long assignmentId) {
		var assignment = assignments.findById(assignmentId).orElseThrow(AttemptListeningService::notFound);
		boolean allowed = users.findById(studentId)
				.filter(user -> "student".equals(user.getRole()) && "active".equals(user.getStatus())).isPresent()
				&& members.existsById(new ClassroomMemberId(assignment.getClassroomId(), studentId))
				&& classrooms.findById(assignment.getClassroomId()).filter(c -> c.getArchivedAt() == null).isPresent();
		if (!allowed) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền nghe tệp này.");
		}
		return assignment;
	}

	private static ResponseStatusException closed() {
		return new ResponseStatusException(HttpStatus.CONFLICT, "Bạn chỉ có thể nghe khi đang làm bài và còn thời gian.");
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Bài này chưa có tệp nghe.");
	}

	public record ListeningStatus(int maxPlays, int remainingPlays) {}

	public record Playback(String contentType, byte[] bytes, int remainingPlays) {}
}
