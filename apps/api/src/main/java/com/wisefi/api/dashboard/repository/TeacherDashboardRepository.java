package com.wisefi.api.dashboard.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.dashboard.dto.response.ClassroomStudent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherDashboardRepository extends JpaRepository<ClassroomEntity, Long> {
	record ClassroomMetricsRow(
			long id,
			String rawName,
			long studentCount,
			long pendingReviewCount,
			long activeExamCount,
			Double averageScore,
			long gradedAssignmentCount,
			Instant archivedAt
	) {
	}

	record RecentAssignmentRow(
			long id,
			long classroomId,
			String classroomRawName,
			String title,
			String mode,
			Instant assignedAt,
			long studentCount,
			long submittedCount,
			long pendingReviewCount,
			long inProgressCount,
			long readyCount
	) {
	}

	record AssignmentMetricsRow(
			long id,
			long classroomId,
			String title,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			boolean monitorTab,
			boolean monitorCamera,
			boolean monitorFullscreen,
			boolean active,
			long startedAttemptCount,
			long submittedCount,
			long pendingReviewCount,
			long readyCount,
			long proctorWarningCount,
			long tabLeaveCount,
			long inProgressCount,
			Double averageScore
	) {
	}

	@Query("""
			select new com.wisefi.api.dashboard.repository.TeacherDashboardRepository$ClassroomMetricsRow(
				c.id,
				c.name,
				(select count(cm) from ClassroomMemberEntity cm where cm.id.classroomId = c.id),
				(select count(t)
				 from AttemptEntity t left join AttemptResultEntity r on r.attemptId = t.id
				 where t.classroomId = c.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.attemptId is null or r.gradingStatus in ('queued', 'processing'))),
				(select count(distinct a.id)
				 from AssignmentEntity a join AttemptEntity t on t.assignmentId = a.id
				 where a.classroomId = c.id
				   and a.mode = 'exam'
				   and t.status in ('awaiting_permission', 'in_progress')),
				(select avg(r.score)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.classroomId = c.id
				   and r.gradingStatus = 'ready'),
				(select count(distinct a.id)
				 from AssignmentEntity a
				 join AttemptEntity t on t.assignmentId = a.id
				 join AttemptResultEntity r on r.attemptId = t.id
				 where a.classroomId = c.id
				   and r.gradingStatus = 'ready'),
				c.archivedAt
			)
			from ClassroomEntity c
			where c.teacherId = :teacherId
			order by c.createdAt desc, c.id desc
			""")
	List<ClassroomMetricsRow> findClassroomsByTeacherId(@Param("teacherId") long teacherId);

	@Query("""
			select new com.wisefi.api.dashboard.repository.TeacherDashboardRepository$ClassroomMetricsRow(
				c.id,
				c.name,
				(select count(cm) from ClassroomMemberEntity cm where cm.id.classroomId = c.id),
				(select count(t)
				 from AttemptEntity t left join AttemptResultEntity r on r.attemptId = t.id
				 where t.classroomId = c.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.attemptId is null or r.gradingStatus in ('queued', 'processing'))),
				(select count(distinct a.id)
				 from AssignmentEntity a join AttemptEntity t on t.assignmentId = a.id
				 where a.classroomId = c.id
				   and a.mode = 'exam'
				   and t.status in ('awaiting_permission', 'in_progress')),
				(select avg(r.score)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.classroomId = c.id
				   and r.gradingStatus = 'ready'),
				(select count(distinct a.id)
				 from AssignmentEntity a
				 join AttemptEntity t on t.assignmentId = a.id
				 join AttemptResultEntity r on r.attemptId = t.id
				 where a.classroomId = c.id
				   and r.gradingStatus = 'ready'),
				c.archivedAt
			)
			from ClassroomEntity c
			where c.id = :classId and c.teacherId = :teacherId
			""")
	Optional<ClassroomMetricsRow> findClassroomByIdAndTeacherId(
			@Param("classId") long classId,
			@Param("teacherId") long teacherId
	);

	@Query("""
			select new com.wisefi.api.dashboard.repository.TeacherDashboardRepository$RecentAssignmentRow(
				a.id,
				a.classroomId,
				c.name,
				ev.title,
				a.mode,
				a.assignedAt,
				(select count(cm) from ClassroomMemberEntity cm where cm.id.classroomId = c.id),
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('submitted', 'timed_out')),
				(select count(t)
				 from AttemptEntity t left join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.attemptId is null or r.gradingStatus in ('queued', 'processing'))),
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('awaiting_permission', 'in_progress')),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id and r.gradingStatus = 'ready')
			)
			from AssignmentEntity a, ClassroomEntity c, ExamVersionEntity ev
			where c.id = a.classroomId
			  and ev.id = a.examVersionId
			  and c.teacherId = :teacherId
			  and c.archivedAt is null
			order by a.assignedAt desc, a.id desc
			""")
	List<RecentAssignmentRow> findRecentAssignmentsByTeacherId(
			@Param("teacherId") long teacherId,
			Pageable pageable
	);

	@Query("""
			select new com.wisefi.api.dashboard.repository.TeacherDashboardRepository$AssignmentMetricsRow(
				a.id,
				a.classroomId,
				ev.title,
				a.mode,
				a.durationSeconds,
				a.assignedAt,
				a.monitorTab,
				a.monitorCamera,
				a.monitorFullscreen,
				a.active,
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.startedAt is not null),
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('submitted', 'timed_out')),
				(select count(t)
				 from AttemptEntity t left join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.attemptId is null or r.gradingStatus in ('queued', 'processing'))),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id and r.gradingStatus = 'ready'),
				(select count(distinct t.studentId)
				 from AttemptEntity t join ProctorEventEntity pe on pe.attemptId = t.id
				 where t.assignmentId = a.id
				   and pe.eventType in ('tab_hidden', 'share_stopped', 'share_interrupted')),
				(select count(pe)
				 from AttemptEntity t join ProctorEventEntity pe on pe.attemptId = t.id
				 where t.assignmentId = a.id and pe.eventType = 'tab_hidden'),
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('awaiting_permission', 'in_progress')),
				(select avg(r.score)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id and r.gradingStatus = 'ready')
			)
			from AssignmentEntity a, ExamVersionEntity ev
			where ev.id = a.examVersionId
			  and a.classroomId = :classId
			order by a.assignedAt desc, a.id desc
			""")
	List<AssignmentMetricsRow> findAssignmentsByClassroomId(@Param("classId") long classId);

	@Query("""
			select new com.wisefi.api.dashboard.dto.response.ClassroomStudent(
				cm.student.id, cm.student.fullName, cm.student.email, cm.joinedAt)
			from ClassroomMemberEntity cm
			where cm.id.classroomId = :classId
			order by cm.student.fullName asc, cm.student.id asc
			""")
	List<ClassroomStudent> findStudentsByClassroomId(@Param("classId") long classId);
}
