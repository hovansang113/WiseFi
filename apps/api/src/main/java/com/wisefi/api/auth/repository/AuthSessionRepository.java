package com.wisefi.api.auth.repository;

import java.time.Instant;

import com.wisefi.api.auth.entity.AuthSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthSessionRepository extends JpaRepository<AuthSessionEntity, Long> {
	@Query("""
			select count(s) > 0
			from AuthSessionEntity s, UserEntity u
			where s.tokenHash = :tokenHash and s.revokedAt is null and s.expiresAt > :now
			  and u.id = s.userId and u.status = 'active' and u.role = :role
			""")
	boolean isActive(@Param("tokenHash") String tokenHash, @Param("role") String role, @Param("now") Instant now);

	@Modifying
	@Query("""
			update AuthSessionEntity s set s.revokedAt = :now
			where s.tokenHash = :tokenHash and s.revokedAt is null
			""")
	void revoke(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

	@Modifying
	@Query("""
			update AuthSessionEntity s set s.revokedAt = :now
			where s.userId = :userId and s.revokedAt is null
			""")
	void revokeAllForUser(@Param("userId") long userId, @Param("now") Instant now);
}
