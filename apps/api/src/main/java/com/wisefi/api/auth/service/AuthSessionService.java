package com.wisefi.api.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

import com.wisefi.api.auth.entity.AuthSessionEntity;
import com.wisefi.api.auth.repository.AuthSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthSessionService {
	private final AuthSessionRepository sessions;

	AuthSessionService(AuthSessionRepository sessions) {
		this.sessions = sessions;
	}

	public void open(long userId, String token, Instant expiresAt) {
		sessions.save(new AuthSessionEntity(userId, tokenHash(token), expiresAt));
	}

	public boolean isActive(String token, String role) {
		return sessions.isActive(tokenHash(token), role, Instant.now());
	}

	@Transactional
	public void revoke(String token) {
		sessions.revoke(tokenHash(token), Instant.now());
	}

	@Transactional
	public void revokeAll(long userId) {
		sessions.revokeAllForUser(userId, Instant.now());
	}

	private static String tokenHash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}
}
