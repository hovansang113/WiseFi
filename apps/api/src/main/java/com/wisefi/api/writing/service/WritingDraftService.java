package com.wisefi.api.writing.service;

import java.util.Optional;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import com.wisefi.api.class_management.repository.ClassroomMemberRepository;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
import com.wisefi.api.exam.entity.ExamVersionEntity;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.user.repository.UserRepository;
import com.wisefi.api.writing.dto.request.SaveWritingDraftRequest;
import com.wisefi.api.writing.dto.response.WritingAssignmentContext;
import com.wisefi.api.writing.dto.response.WritingDraftResponse;
import com.wisefi.api.writing.entity.WritingDraftEntity;
import com.wisefi.api.writing.repository.WritingDraftRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WritingDraftService {
	public enum DraftErrorCode {
		INVALID_ASSIGNMENT,
		STUDENT_NOT_ACTIVE,
		ASSIGNMENT_FORBIDDEN,
		SUBMISSION_FINALIZED,
		VERSION_CONFLICT
	}

	public static final class WritingDraftException extends RuntimeException {
		private final DraftErrorCode errorCode;

		public WritingDraftException(DraftErrorCode errorCode, String message) {
			super(message);
			this.errorCode = errorCode;
		}

		public DraftErrorCode errorCode() {
			return errorCode;
		}
	}

	private final UserRepository users;
	private final WritingDraftRepository writingDrafts;
	private final AssignmentRepository assignments;
	private final ClassroomRepository classrooms;
	private final ClassroomMemberRepository classroomMembers;
	private final ExamVersionRepository examVersions;
	private final AttemptRepository attempts;

	public WritingDraftService(
			UserRepository users,
			WritingDraftRepository writingDrafts,
			AssignmentRepository assignments,
			ClassroomRepository classrooms,
			ClassroomMemberRepository classroomMembers,
			ExamVersionRepository examVersions,
			AttemptRepository attempts) {
		this.users = users;
		this.writingDrafts = writingDrafts;
		this.assignments = assignments;
		this.classrooms = classrooms;
		this.classroomMembers = classroomMembers;
		this.examVersions = examVersions;
		this.attempts = attempts;
	}

	@Transactional(readOnly = true)
	public WritingDraftResponse getDraft(long studentId, long assignmentId) {
		WritingAssignmentContext context = validateStudentAndAssignment(studentId, assignmentId);
		return writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId)
				.map(draft -> toResponse(draft, context))
				.orElseGet(() -> new WritingDraftResponse(null, assignmentId, "", 0, 0L, null, context));
	}

	@Transactional
	public WritingDraftResponse saveDraft(long studentId, long assignmentId, SaveWritingDraftRequest request) {
		WritingAssignmentContext context = validateStudentAndAssignment(studentId, assignmentId);
		if (context != null && !context.editable()) {
			throw new WritingDraftException(
					DraftErrorCode.SUBMISSION_FINALIZED,
					"Submitted or timed-out assignments cannot be modified.");
		}

		String content = request.content();
		int wordCount = countWords(content);

		try {
			Optional<WritingDraftEntity> existingOpt =
					writingDrafts.findByStudentIdAndAssignmentId(studentId, assignmentId);
			WritingDraftEntity saved;
			if (existingOpt.isPresent()) {
				WritingDraftEntity existing = existingOpt.get();
				if (request.expectedVersion() != null
						&& !request.expectedVersion().equals(existing.getVersion())) {
					throw new WritingDraftException(
							DraftErrorCode.VERSION_CONFLICT,
							"A newer draft version already exists on the server.");
				}
				existing.updateDraft(content, wordCount);
				saved = writingDrafts.saveAndFlush(existing);
			} else {
				if (request.expectedVersion() != null && request.expectedVersion() != 0L) {
					throw new WritingDraftException(
							DraftErrorCode.VERSION_CONFLICT,
							"Draft version mismatch for initial save.");
				}
				WritingDraftEntity created = new WritingDraftEntity(studentId, assignmentId, content, wordCount);
				saved = writingDrafts.saveAndFlush(created);
			}
			return toResponse(saved, context);
		} catch (ObjectOptimisticLockingFailureException | DataIntegrityViolationException exception) {
			throw new WritingDraftException(
					DraftErrorCode.VERSION_CONFLICT,
					"Draft was updated concurrently. Please reload the latest version.");
		}
	}

	private WritingAssignmentContext validateStudentAndAssignment(long studentId, long assignmentId) {
		if (assignmentId <= 0) {
			throw new WritingDraftException(
					DraftErrorCode.INVALID_ASSIGNMENT,
					"Assignment ID must be positive.");
		}

		users.findById(studentId)
				.filter(user -> "student".equals(user.getRole()) && "active".equals(user.getStatus()))
				.orElseThrow(() -> new WritingDraftException(
						DraftErrorCode.STUDENT_NOT_ACTIVE,
						"Active student account is required."));

		Optional<AssignmentEntity> assignmentOpt = assignments.findById(assignmentId);
		if (assignmentOpt.isEmpty()) {
			// Teacher Assignment Creation for writing is not yet implemented; allow draft storage
			// for authenticated students without inventing a fake Assignment record.
			return null;
		}

		AssignmentEntity assignment = assignmentOpt.get();
		ClassroomEntity classroom = classrooms.findById(assignment.getClassroomId())
				.filter(c -> c.getArchivedAt() == null)
				.orElseThrow(() -> new WritingDraftException(
						DraftErrorCode.ASSIGNMENT_FORBIDDEN,
						"Assignment classroom is unavailable."));

		boolean enrolled = classroomMembers.existsById(
				new ClassroomMemberId(assignment.getClassroomId(), studentId));
		if (!enrolled) {
			throw new WritingDraftException(
					DraftErrorCode.ASSIGNMENT_FORBIDDEN,
					"You are not enrolled in this assignment's classroom.");
		}

		String title = examVersions.findById(assignment.getExamVersionId())
				.map(ExamVersionEntity::getTitle)
				.orElse("Bài tập #" + assignmentId);

		boolean editable = attempts.findByAssignmentIdAndStudentId(assignmentId, studentId)
				.map(AttemptEntity::getStatus)
				.map(status -> !"submitted".equals(status) && !"timed_out".equals(status))
				.orElse(true);

		return new WritingAssignmentContext(
				assignment.getId(),
				classroom.getId(),
				TeacherDashboardService.extractCode(classroom.getName(), classroom.getId()),
				TeacherDashboardService.extractDisplayName(classroom.getName()),
				title,
				assignment.getMode(),
				assignment.getDurationSeconds(),
				editable);
	}

	static int countWords(String content) {
		if (content == null) {
			return 0;
		}
		String trimmed = content.trim();
		if (trimmed.isEmpty()) {
			return 0;
		}
		return trimmed.split("\\s+").length;
	}

	private static WritingDraftResponse toResponse(WritingDraftEntity draft, WritingAssignmentContext context) {
		return new WritingDraftResponse(
				draft.getId(),
				draft.getAssignmentId(),
				draft.getContent(),
				draft.getWordCount(),
				draft.getVersion(),
				draft.getUpdatedAt(),
				context);
	}
}
