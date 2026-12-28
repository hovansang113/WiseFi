package com.wisefi.api.submission.repository;

import java.time.Instant;
import java.util.List;

import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.attempt.entity.AttemptResultEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface TeacherSubmissionRepository extends Repository<AssignmentEntity, Long> {
	@Query("""
			select count(a) > 0 from AssignmentEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join UserEntity t on t.id = c.teacherId
			where a.id = :assignmentId and c.id = :classId and t.id = :teacherId
				and t.role = 'teacher' and t.status = 'active'
			""")
	boolean ownsAssignment(long teacherId, long classId, long assignmentId);

	@Query("""
			select new com.wisefi.api.submission.repository.TeacherSubmissionRepository$SubmissionRow(
				u.id, u.fullName, a.status, a.submittedAt, r)
			from AttemptEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join UserEntity u on u.id = a.studentId
			left join AttemptResultEntity r on r.attemptId = a.id
			where a.assignmentId = :assignmentId and c.id = :classId and c.teacherId = :teacherId
				and a.status in ('submitted', 'timed_out')
			order by u.fullName, u.id
			""")
	List<SubmissionRow> findSubmitted(long teacherId, long classId, long assignmentId);

	record SubmissionRow(long studentId, String studentName, String attemptStatus,
			Instant submittedAt, AttemptResultEntity result) {
	}
}
