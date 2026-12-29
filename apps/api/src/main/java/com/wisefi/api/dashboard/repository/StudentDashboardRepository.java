package com.wisefi.api.dashboard.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.class_management.entity.ClassroomEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

public interface StudentDashboardRepository extends JpaRepository<ClassroomEntity, Long> {
	interface StudentClassroomRow {
		long getId();

		String getRawName();

		String getTeacherName();
	}

	interface StudentAssignmentRow {
		long getId();

		long getClassroomId();

		String getClassroomRawName();

		String getTitle();

		String getMode();

		Integer getDurationSeconds();

		Instant getAssignedAt();

		Instant getDueAt();

		boolean getMonitorTab();

		boolean getRecordingRequired();

		boolean getMonitorCamera();

		boolean getMonitorFullscreen();

		Long getAttemptId();

		String getAttemptStatus();

		String getGradingStatus();

		BigDecimal getScore();
	}

	@Query("""
			select c.id as id,
				c.name as rawName,
				t.fullName as teacherName
			from ClassroomMemberEntity m
			join ClassroomEntity c on c.id = m.id.classroomId
			join UserEntity t on t.id = c.teacherId
			where m.id.studentId = :studentId
				and c.archivedAt is null
			order by c.createdAt desc, c.id desc
			""")
	List<StudentClassroomRow> findEnrolledClassrooms(@Param("studentId") long studentId);

	@Query("""
			select c.id as id,
				c.name as rawName,
				t.fullName as teacherName
			from ClassroomMemberEntity m
			join ClassroomEntity c on c.id = m.id.classroomId
			join UserEntity t on t.id = c.teacherId
			where m.id.classroomId = :classroomId
				and m.id.studentId = :studentId
				and c.archivedAt is null
			""")
	Optional<StudentClassroomRow> findEnrolledClassroom(
			@Param("studentId") long studentId, @Param("classroomId") long classroomId);

	@Query("""
			select a.id as id,
				a.classroomId as classroomId,
				c.name as classroomRawName,
				v.title as title,
				a.mode as mode,
				a.durationSeconds as durationSeconds,
				a.assignedAt as assignedAt,
				a.dueAt as dueAt,
				a.monitorTab as monitorTab,
				a.recordingRequired as recordingRequired,
				a.monitorCamera as monitorCamera,
				a.monitorFullscreen as monitorFullscreen,
				att.id as attemptId,
				att.status as attemptStatus,
				res.gradingStatus as gradingStatus,
				coalesce(res.teacherScore, res.score) as score
			from AssignmentEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join ClassroomMemberEntity m on m.id.classroomId = c.id and m.id.studentId = :studentId
			join ExamVersionEntity v on v.id = a.examVersionId
			left join AttemptEntity att on att.assignmentId = a.id and att.studentId = :studentId
			left join AttemptResultEntity res on res.attemptId = att.id
				and (a.mode <> 'exam' or res.reviewStatus = 'sent')
			where c.archivedAt is null
			  and a.active = true
			  and v.approvedAt is not null
			order by a.assignedAt desc, a.id desc
			""")
	List<StudentAssignmentRow> findAllAssignmentsForStudent(@Param("studentId") long studentId);

	@Query("""
			select a.id as id,
				a.classroomId as classroomId,
				c.name as classroomRawName,
				v.title as title,
				a.mode as mode,
				a.durationSeconds as durationSeconds,
				a.assignedAt as assignedAt,
				a.dueAt as dueAt,
				a.monitorTab as monitorTab,
				a.recordingRequired as recordingRequired,
				a.monitorCamera as monitorCamera,
				a.monitorFullscreen as monitorFullscreen,
				att.id as attemptId,
				att.status as attemptStatus,
				res.gradingStatus as gradingStatus,
				coalesce(res.teacherScore, res.score) as score
			from AssignmentEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join ClassroomMemberEntity m on m.id.classroomId = c.id and m.id.studentId = :studentId
			join ExamVersionEntity v on v.id = a.examVersionId
			left join AttemptEntity att on att.assignmentId = a.id and att.studentId = :studentId
			left join AttemptResultEntity res on res.attemptId = att.id
				and (a.mode <> 'exam' or res.reviewStatus = 'sent')
			where a.classroomId = :classroomId
				and c.archivedAt is null
				and a.active = true
				and v.approvedAt is not null
			order by a.assignedAt desc, a.id desc
			""")
	List<StudentAssignmentRow> findAssignmentsForStudentInClass(
			@Param("studentId") long studentId, @Param("classroomId") long classroomId);
}
