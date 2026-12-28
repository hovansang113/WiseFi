package com.wisefi.api.progress.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherProgressRepository extends JpaRepository<ClassroomEntity, Long> {
	record ClassroomRow(
			long id,
			String rawName,
			long studentCount
	) {
	}

	record AssignmentScoreRow(
			long id,
			String title,
			String mode,
			Instant assignedAt,
			long gradedCount,
			long approvedOrSentCount,
			long sentCount,
			Double averageScore
	) {
	}

	record StudentAttemptRow(
			long studentId,
			String studentName,
			Long attemptId,
			String attemptStatus,
			Instant submittedAt,
			AttemptResultEntity result
	) {
	}

	record StudentEffectiveScoreRow(
			long studentId,
			BigDecimal effectiveScore
	) {
	}

	record TopicPracticeRow(
			long studentId,
			String topicLabel,
			long totalAttempts,
			long correctAttempts
	) {
	}

	@Query("""
			select new com.wisefi.api.progress.repository.TeacherProgressRepository$ClassroomRow(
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
			select new com.wisefi.api.progress.repository.TeacherProgressRepository$AssignmentScoreRow(
				a.id,
				v.title,
				a.mode,
				a.assignedAt,
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.teacherScore is not null or r.aiDraftScore is not null or r.score is not null)),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus in ('approved', 'sent')),
				(select count(t)
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and r.reviewStatus = 'sent'),
				(select avg(coalesce(r.teacherScore, r.score, r.aiDraftScore))
				 from AttemptEntity t join AttemptResultEntity r on r.attemptId = t.id
				 where t.assignmentId = a.id
				   and t.status in ('submitted', 'timed_out')
				   and (r.teacherScore is not null or r.score is not null or r.aiDraftScore is not null))
			)
			from AssignmentEntity a, ClassroomEntity c, ExamVersionEntity v
			where c.id = a.classroomId
			  and v.id = a.examVersionId
			  and a.classroomId = :classId
			  and c.teacherId = :teacherId
			order by a.assignedAt desc, a.id desc
			""")
	List<AssignmentScoreRow> findAssignmentsForClass(
			@Param("teacherId") long teacherId,
			@Param("classId") long classId);

	@Query("""
			select new com.wisefi.api.progress.repository.TeacherProgressRepository$StudentAttemptRow(
				u.id,
				u.fullName,
				t.id,
				t.status,
				t.submittedAt,
				r
			)
			from ClassroomMemberEntity cm
			join cm.student u
			left join AttemptEntity t on t.assignmentId = :assignmentId and t.studentId = u.id
			left join AttemptResultEntity r on r.attemptId = t.id
			where cm.id.classroomId = :classId
			order by u.fullName asc, u.id asc
			""")
	List<StudentAttemptRow> findRosterAttemptsForAssignment(
			@Param("classId") long classId,
			@Param("assignmentId") long assignmentId);

	@Query("""
			select new com.wisefi.api.progress.repository.TeacherProgressRepository$StudentEffectiveScoreRow(
				t.studentId,
				coalesce(r.teacherScore, r.score, r.aiDraftScore)
			)
			from AttemptEntity t
			join AttemptResultEntity r on r.attemptId = t.id
			where t.assignmentId = :assignmentId
			  and t.status in ('submitted', 'timed_out')
			  and (r.teacherScore is not null or r.score is not null or r.aiDraftScore is not null)
			""")
	List<StudentEffectiveScoreRow> findEffectiveScoresForAssignment(@Param("assignmentId") long assignmentId);

	@Query("""
			select new com.wisefi.api.progress.repository.TeacherProgressRepository$TopicPracticeRow(
				sp.studentId,
				sp.topicLabel,
				count(sp),
				coalesce(sum(case when sp.correct = true then 1L else 0L end), 0L)
			)
			from SelfPracticeAttemptEntity sp
			where sp.assignmentId = :assignmentId
			group by sp.studentId, sp.topicLabel
			""")
	List<TopicPracticeRow> findSelfPracticeStatsByAssignment(@Param("assignmentId") long assignmentId);
}
