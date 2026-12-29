package com.wisefi.api.submission.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.class_management.entity.ClassroomEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentSubmissionRepository extends JpaRepository<ClassroomEntity, Long> {
	record SubmissionRow(
			long assignmentId,
			long classroomId,
			String classroomRawName,
			String teacherName,
			String title,
			String mode,
			Long attemptId,
			String attemptStatus,
			Instant startedAt,
			Instant deadlineAt,
			Instant submittedAt,
			String gradingStatus,
			BigDecimal score,
			Integer correctCount,
			Integer incorrectCount,
			Integer blankCount,
			String itemResultsJson,
			String topicAnalysisJson,
			String analysisStatus,
			Instant gradedAt,
			String reviewStatus,
			BigDecimal teacherScore,
			Instant reviewedAt,
			Instant analyzedAt,
			Instant releasedAt,
			String questionsJson,
			String answerKeyJson,
			String examLayoutJson,
			String instructions
	) {
		public SubmissionRow(
				long assignmentId, long classroomId, String classroomRawName, String teacherName, String title,
				String mode, Long attemptId, String attemptStatus, Instant startedAt, Instant deadlineAt,
				Instant submittedAt, String gradingStatus, BigDecimal score, Integer correctCount,
				Integer incorrectCount, Integer blankCount, String itemResultsJson, String topicAnalysisJson,
				String analysisStatus, Instant gradedAt, String reviewStatus, BigDecimal teacherScore,
				Instant reviewedAt, Instant analyzedAt, Instant releasedAt, String questionsJson,
				String answerKeyJson) {
			this(assignmentId, classroomId, classroomRawName, teacherName, title, mode, attemptId, attemptStatus,
					startedAt, deadlineAt, submittedAt, gradingStatus, score, correctCount, incorrectCount, blankCount,
					itemResultsJson, topicAnalysisJson, analysisStatus, gradedAt, reviewStatus, teacherScore,
					reviewedAt, analyzedAt, releasedAt, questionsJson, answerKeyJson, null, null);
		}
	}

	@Query("""
			select new com.wisefi.api.submission.repository.StudentSubmissionRepository$SubmissionRow(
				a.id,
				a.classroomId,
				c.name,
				t.fullName,
				v.title,
				a.mode,
				att.id,
				att.status,
				att.startedAt,
				att.deadlineAt,
				att.submittedAt,
				res.gradingStatus,
				res.score,
				res.correctCount,
				res.incorrectCount,
				res.blankCount,
				res.itemResults,
				res.topicAnalysis,
				res.analysisStatus,
				res.gradedAt,
				res.reviewStatus,
				res.teacherScore,
				res.reviewedAt,
				res.analyzedAt,
				res.releasedAt,
				v.questions,
				case when att.status in ('submitted', 'timed_out') and res.gradingStatus = 'ready'
					and (a.mode <> 'exam' or res.reviewStatus = 'sent')
					then v.answerKey else null end,
				v.examLayout,
				v.instructions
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
	Optional<SubmissionRow> findSubmissionForStudent(
			@Param("studentId") long studentId,
			@Param("assignmentId") long assignmentId);

	record ReleasedResultRow(
			long assignmentId,
			long classroomId,
			String classroomRawName,
			String assignmentTitle,
			String mode,
			BigDecimal score,
			Integer correctCount,
			Integer incorrectCount,
			Integer blankCount,
			String itemResultsJson,
			String topicAnalysisJson,
			String analysisStatus,
			Instant gradedAt,
			Instant reviewedAt,
			Instant analyzedAt
	) {
	}

	@Query("""
			select new com.wisefi.api.submission.repository.StudentSubmissionRepository$ReleasedResultRow(
				a.id,
				a.classroomId,
				c.name,
				v.title,
				a.mode,
				res.score,
				res.correctCount,
				res.incorrectCount,
				res.blankCount,
				res.itemResults,
				res.topicAnalysis,
				res.analysisStatus,
				res.gradedAt,
				res.reviewedAt,
				res.analyzedAt
			)
			from AssignmentEntity a
			join ClassroomEntity c on c.id = a.classroomId
			join ClassroomMemberEntity m on m.id.classroomId = c.id and m.id.studentId = :studentId
			join UserEntity u on u.id = m.id.studentId and u.role = 'student' and u.status = 'active'
			join ExamVersionEntity v on v.id = a.examVersionId
			join AttemptEntity att on att.assignmentId = a.id and att.studentId = :studentId
			join AttemptResultEntity res on res.attemptId = att.id
			where c.archivedAt is null
			  and att.status in ('submitted', 'timed_out')
			  and res.gradingStatus = 'ready'
			  and (a.mode <> 'exam' or res.reviewStatus = 'sent')
			order by coalesce(res.releasedAt, res.gradedAt) desc, a.id desc
			""")
	List<ReleasedResultRow> findReleasedResultsForStudent(@Param("studentId") long studentId);
}
