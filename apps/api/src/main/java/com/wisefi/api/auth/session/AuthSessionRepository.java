package com.wisefi.api.auth.session;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AuthSessionRepository extends JpaRepository<AuthSessionEntity, Long> {
	@Query("""
			select count(s) > 0
			from AuthSessionEntity s, UserEntity u
			where s.tokenHash = :tokenHash and s.revokedAt is null and s.expiresAt > :now
			  and u.id = s.userId and u.status = 'active'
			""")
	boolean isActive(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

	@Modifying
	@Query("""
			update AuthSessionEntity s set s.revokedAt = :now
			where s.tokenHash = :tokenHash and s.revokedAt is null
			""")
	void revoke(@Param("tokenHash") String tokenHash, @Param("now") Instant now);
}
