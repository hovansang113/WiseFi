package com.wisefi.api.assignment.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.wisefi.api.assignment.dto.AssignExamRequest;
import com.wisefi.api.assignment.dto.response.AssignedExamResponse;
import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExamAssignmentService {
	private final ExamVersionRepository versions;
	private final ClassroomRepository classrooms;
	private final AssignmentRepository assignments;

	public ExamAssignmentService(ExamVersionRepository versions, ClassroomRepository classrooms,
			AssignmentRepository assignments) {
		this.versions = versions;
		this.classrooms = classrooms;
		this.assignments = assignments;
	}

	@Transactional
	public List<AssignedExamResponse> assign(long teacherId, long versionId, AssignExamRequest request) {
		var version = versions.findOwned(teacherId, versionId).orElseThrow(ExamAssignmentService::notFound);
		if (version.getApprovedAt() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ có thể giao đề đã duyệt.");
		}
		if (request.mode() == AssignExamRequest.Mode.EXAM && request.durationMinutes() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exam cần có thời lượng làm bài.");
		}
		if (request.mode() == AssignExamRequest.Mode.PRACTICE
				&& (request.durationMinutes() != null || Boolean.TRUE.equals(request.monitorTab())
						|| Boolean.TRUE.equals(request.recordingRequired()))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Practice không dùng giới hạn giờ hoặc giám sát.");
		}
		if (request.dueAt() != null && !request.dueAt().isAfter(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hạn nộp phải ở thời điểm trong tương lai.");
		}

		List<Long> classIds = request.classroomIds().stream().distinct().sorted().toList();
		if (classIds.size() != request.classroomIds().size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Danh sách lớp có mục trùng lặp.");
		}
		var ownedClasses = new ArrayList<Long>(classIds.size());
		for (long classId : classIds) {
			var classroom = classrooms.findByIdAndTeacherIdForUpdate(classId, teacherId).orElse(null);
			if (classroom == null) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ có thể giao đề cho lớp của bạn.");
			}
			if (classroom.getArchivedAt() != null) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Không thể giao đề cho lớp đã lưu trữ.");
			}
			if (assignments.existsByClassroomIdAndExamVersionId(classId, versionId)) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Đề này đã được giao cho một lớp đã chọn.");
			}
			ownedClasses.add(classId);
		}

		int durationSeconds = request.mode() == AssignExamRequest.Mode.EXAM
				? Math.multiplyExact(request.durationMinutes(), 60) : 0;
		String mode = request.mode().name().toLowerCase(java.util.Locale.ROOT);
		var created = assignments.saveAll(ownedClasses.stream()
				.map(classId -> new AssignmentEntity(classId, versionId, teacherId, mode,
						durationSeconds == 0 ? null : durationSeconds,
						request.mode() == AssignExamRequest.Mode.EXAM && Boolean.TRUE.equals(request.monitorTab()),
						request.mode() == AssignExamRequest.Mode.EXAM && Boolean.TRUE.equals(request.recordingRequired()),
						request.dueAt(), request.rubric().name().toLowerCase(java.util.Locale.ROOT)))
				.toList());
		return created.stream().map(item -> new AssignedExamResponse(item.getId(), item.getClassroomId(),
				item.getExamVersionId(), version.getTitle(), item.getMode(), item.getDurationSeconds(), item.isMonitorTab(),
				item.isRecordingRequired(), item.getDueAt(), item.getRubric())).toList();
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi.");
	}
}
