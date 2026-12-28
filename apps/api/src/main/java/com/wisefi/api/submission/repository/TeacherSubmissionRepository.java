package com.wisefi.api.submission.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherSubmissionRepository extends JpaRepository<ClassroomEntity, Long> {
	record ClassroomRow(
			long id,
			String rawName,
			long studentCount
	) {
	}

	record AssignmentHeaderRow(
			long id,
			String title,
			String mode,
			Integer durationSeconds,
			Instant assignedAt
	) {
	}

	record AssignmentOverviewRow(
			long id,
			String title,
			String mode,
			Integer durationSeconds,
			Instant assignedAt,
			long submittedCount,
			long inProgressCount,
			long aiProcessingCount,
			long pendingReviewCount,
			long approvedCount,
			long sentCount,
			long proctorWarningCount,
			long tabLeaveCount
	) {
	}

	record StatusCountsRow(
			long all,
			long aiProcessing,
			long pendingReview,
			long approved,
			long sent
	) {
	}

	record SubmissionRow(
			long attemptId,
			long studentId,
			String studentName,
			String attemptStatus,
			Instant submittedAt,
			Instant deadlineAt,
			String reviewStatus,
			BigDecimal aiDraftScore,
			BigDecimal teacherScore,
			BigDecimal fallbackScore
	) {
	}

	record ProctorEventRow(
			long id,
			long attemptId,
			String eventType,
			Instant observedAt,
			Instant receivedAt
	) {
	}

	record SubmissionResultRow(
			long studentId,
			String studentName,
			String attemptStatus,
			Instant submittedAt,
			AttemptResultEntity result
	) {
	}

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$ClassroomRow(
				c.id,
				c.name,
				(select count(cm) from ClassroomMemberEntity cm where cm.id.classroomId = c.id)
			)
			from ClassroomEntity c
			where c.id = :classId
			  and c.teacherId = :teacherId
			""")
	Optional<ClassroomRow> findClassroomForTeacher(
			@Param("teacherId") long teacherId,
			@Param("classId") long classId);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$AssignmentOverviewRow(
				a.id,
				v.title,
				a.mode,
				a.durationSeconds,
				a.assignedAt,
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('submitted', 'timed_out')),
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('awaiting_permission', 'in_progress')),
				(select count(t)
				 from AttemptEntity t left join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.attemptId is null or r.reviewStatus = 'ai_processing')),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'pending_review'),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'approved'),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'sent'),
				(select count(distinct t.studentId)
				 from AttemptEntity t join ProctorEventEntity pe on pe.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and pe.eventType in ('tab_hidden', 'share_stopped', 'share_interrupted')),
				(select count(pe)
				 from AttemptEntity t join ProctorEventEntity pe on pe.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and pe.eventType = 'tab_hidden')
			)
			from AssignmentEntity a, ClassroomEntity c, ExamVersionEntity v
			where c.id = a.classroomId
			  and v.id = a.examVersionId
			  and a.classroomId = :classId
			  and c.teacherId = :teacherId
			order by a.assignedAt desc, a.id desc
			""")
	List<AssignmentOverviewRow> findAssignmentsOverview(
			@Param("teacherId") long teacherId,
			@Param("classId") long classId);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$AssignmentHeaderRow(
				a.id,
				v.title,
				a.mode,
				a.durationSeconds,
				a.assignedAt
			)
			from AssignmentEntity a, ClassroomEntity c, ExamVersionEntity v
			where a.id = :assignmentId
			  and a.classroomId = :classId
			  and c.id = a.classroomId
			  and v.id = a.examVersionId
			  and c.teacherId = :teacherId
			""")
	Optional<AssignmentHeaderRow> findAssignmentForTeacher(
			@Param("teacherId") long teacherId,
			@Param("classId") long classId,
			@Param("assignmentId") long assignmentId);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$StatusCountsRow(
				(select count(t) from AttemptEntity t
				 where t.assignmentId = a.id and t.status in ('submitted', 'timed_out')),
				(select count(t)
				 from AttemptEntity t left join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.attemptId is null or r.reviewStatus = 'ai_processing')),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'pending_review'),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'approved'),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'sent')
			)
			from AssignmentEntity a
			where a.id = :assignmentId
			""")
	StatusCountsRow countSubmissionsByStatus(@Param("assignmentId") long assignmentId);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$SubmissionRow(
				t.id,
				t.studentId,
				u.fullName,
				t.status,
				t.submittedAt,
				t.deadlineAt,
				coalesce(r.reviewStatus, 'ai_processing'),
				r.aiDraftScore,
				r.teacherScore,
				r.score
			)
			from AttemptEntity t
			join UserEntity u on u.id = t.studentId
			left join AttemptResultEntity r on r.attemptId = t.id
			where t.assignmentId = :assignmentId
			  and t.status in ('submitted', 'timed_out')
			  and (:status = 'all' or coalesce(r.reviewStatus, 'ai_processing') = :status)
			order by t.submittedAt desc, t.id desc
			""")
	List<SubmissionRow> findSubmissions(
			@Param("assignmentId") long assignmentId,
			@Param("status") String status,
			Pageable pageable);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$ProctorEventRow(
				pe.id,
				pe.attemptId,
				pe.eventType,
				pe.observedAt,
				pe.receivedAt
			)
			from ProctorEventEntity pe
			where pe.attemptId in :attemptIds
			order by pe.attemptId asc, coalesce(pe.observedAt, pe.receivedAt) asc, pe.id asc
			""")
	List<ProctorEventRow> findProctorEventsByAttemptIds(@Param("attemptIds") List<Long> attemptIds);

	@Query("""
			select count(a) > 0 from AssignmentEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join UserEntity t on t.id = c.teacherId
			where a.id = :assignmentId and c.id = :classId and t.id = :teacherId
				and t.role = 'teacher' and t.status = 'active'
			""")
	boolean ownsAssignment(long teacherId, long classId, long assignmentId);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$SubmissionResultRow(
				u.id, u.fullName, a.status, a.submittedAt, r)
			from AttemptEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join UserEntity u on u.id = a.studentId
			left join AttemptResultEntity r on r.attemptId = a.id
			where a.assignmentId = :assignmentId and c.id = :classId and c.teacherId = :teacherId
				and a.status in ('submitted', 'timed_out')
			order by u.fullName, u.id
			""")
	List<SubmissionResultRow> findSubmitted(long teacherId, long classId, long assignmentId);
}
