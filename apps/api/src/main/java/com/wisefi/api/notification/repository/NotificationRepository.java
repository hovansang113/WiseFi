package com.wisefi.api.notification.repository;

import java.util.List;
import java.util.Optional;

import com.wisefi.api.notification.entity.NotificationEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {
	@Query("""
			select n from NotificationEntity n
			where n.recipientId = :recipientId and n.role = :role
			order by n.createdAt desc, n.id desc
			""")
	List<NotificationEntity> findByRecipient(
			@Param("recipientId") long recipientId,
			@Param("role") String role,
			Pageable pageable);

	@Query("""
			select n from NotificationEntity n
			where n.recipientId = :recipientId and n.role = :role and n.isRead = false
			order by n.createdAt desc, n.id desc
			""")
	List<NotificationEntity> findUnreadByRecipient(
			@Param("recipientId") long recipientId,
			@Param("role") String role,
			Pageable pageable);

	@Query("""
			select count(n) from NotificationEntity n
			where n.recipientId = :recipientId and n.role = :role and n.isRead = false
			""")
	long countUnreadByRecipient(
			@Param("recipientId") long recipientId,
			@Param("role") String role);

	Optional<NotificationEntity> findByIdAndRecipientIdAndRole(long id, long recipientId, String role);

	boolean existsByDedupeKey(String dedupeKey);

	@Query("""
			select n from NotificationEntity n
			where n.recipientId = :recipientId
			  and n.role = 'teacher'
			  and n.type = :type
			  and n.targetUrl = :targetUrl
			  and n.isRead = false
			order by n.createdAt desc, n.id desc
			""")
	List<NotificationEntity> findUnreadTeacherNotificationsForTarget(
			@Param("recipientId") long recipientId,
			@Param("type") String type,
			@Param("targetUrl") String targetUrl,
			Pageable pageable);

	@Modifying
	@Query("""
			update NotificationEntity n
			set n.isRead = true
			where n.recipientId = :recipientId and n.role = :role and n.isRead = false
			""")
	int markAllReadByRecipient(
			@Param("recipientId") long recipientId,
			@Param("role") String role);
}
