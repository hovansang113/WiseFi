package com.wisefi.api.pre_exam.repository;

import java.time.Instant;
import java.util.Optional;

import com.wisefi.api.class_management.entity.ClassroomEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentPreExamRepository extends JpaRepository<ClassroomEntity, Long> {
	record PreExamAssignmentRow(
			long assignmentId,
			long classroomId,
			String classroomRawName,
			String teacherName,
			String title,
			String examLayoutJson,
			String questionsJson,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			Instant scheduledStartAt,
			Instant dueAt,
			boolean monitorTab,
			boolean recordingRequired,
			Long attemptId,
			String attemptStatus,
			String gradingStatus
	) {
		public PreExamAssignmentRow(
				long assignmentId,
				long classroomId,
				String classroomRawName,
				String teacherName,
				String title,
				String examLayoutJson,
				String questionsJson,
				String mode,
				Integer durationSeconds,
				Instant assignedAt,
				Instant dueAt,
				boolean monitorTab,
				boolean recordingRequired,
				Long attemptId,
				String attemptStatus,
				String gradingStatus) {
			this(
					assignmentId,
					classroomId,
					classroomRawName,
					teacherName,
					title,
					examLayoutJson,
					questionsJson,
					mode,
					durationSeconds,
					assignedAt,
					null,
					dueAt,
					monitorTab,
					recordingRequired,
					attemptId,
					attemptStatus,
					gradingStatus);
		}
	}

	@Query("""
			select new com.wisefi.api.pre_exam.repository.StudentPreExamRepository$PreExamAssignmentRow(
				a.id,
				a.classroomId,
				c.name,
				t.fullName,
				v.title,
				v.examLayout,
				v.questions,
				a.mode,
				a.durationSeconds,
				a.assignedAt,
				a.dueAt,
				a.monitorTab,
				a.recordingRequired,
				att.id,
				att.status,
				res.gradingStatus
			)
			from AssignmentEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join ClassroomMemberEntity m on m.id.classroomId = c.id and m.id.studentId = :studentId
			join UserEntity u on u.id = m.id.studentId and u.role = 'student' and u.status = 'active'
			join UserEntity t on t.id = c.teacherId
			join ExamVersionEntity v on v.id = a.examVersionId
			left join AttemptEntity att on att.assignmentId = a.id and att.studentId = :studentId
			left join AttemptResultEntity res on res.attemptId = att.id
			where a.id = :assignmentId
			  and c.archivedAt is null
			""")
	Optional<PreExamAssignmentRow> findAssignmentForStudent(
			@Param("studentId") long studentId,
			@Param("assignmentId") long assignmentId);
}
