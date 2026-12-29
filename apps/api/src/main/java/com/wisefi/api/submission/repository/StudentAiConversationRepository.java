package com.wisefi.api.submission.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.submission.entity.StudentAiConversationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentAiConversationRepository extends JpaRepository<StudentAiConversationEntity, Long> {
	record ConversationSummaryRow(
			long conversationId,
			long assignmentId,
			long attemptId,
			long classroomId,
			String classroomRawName,
			String assignmentTitle,
			String questionId,
			String questionType,
			String sectionLabel,
			String topicLabel,
			String questionPreview,
			Instant updatedAt,
			long messageCount
	) {
	}

	Optional<StudentAiConversationEntity> findByStudentIdAndAttemptIdAndQuestionId(
			long studentId,
			long attemptId,
			String questionId);

	@Query("""
			select new com.wisefi.api.submission.repository.StudentAiConversationRepository$ConversationSummaryRow(
				conv.id,
				conv.assignmentId,
				conv.attemptId,
				c.id,
				c.name,
				v.title,
				conv.questionId,
				conv.questionType,
				conv.sectionLabel,
				conv.topicLabel,
				conv.questionPreview,
				conv.updatedAt,
				count(msg.id)
			)
			from StudentAiConversationEntity conv
			join AssignmentEntity a on a.id = conv.assignmentId
			join ClassroomEntity c on c.id = a.classroomId
			join ExamVersionEntity v on v.id = a.examVersionId
			left join StudentAiMessageEntity msg on msg.conversationId = conv.id
			where conv.studentId = :studentId
			  and c.archivedAt is null
			group by conv.id, conv.assignmentId, conv.attemptId, c.id, c.name, v.title,
				conv.questionId, conv.questionType, conv.sectionLabel, conv.topicLabel,
				conv.questionPreview, conv.updatedAt
			order by conv.updatedAt desc
			""")
	List<ConversationSummaryRow> findSummariesForStudent(@Param("studentId") long studentId);
}
