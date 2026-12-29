package com.wisefi.api.submission.repository;

import java.util.List;

import com.wisefi.api.submission.entity.StudentAiMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentAiMessageRepository extends JpaRepository<StudentAiMessageEntity, Long> {
	List<StudentAiMessageEntity> findByConversationIdOrderByCreatedAtAscIdAsc(long conversationId);

	void deleteByConversationId(long conversationId);
}
