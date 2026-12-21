package com.wisefi.api.auth.security;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
	static final String ISSUER = "wisefi";
	static final String AUDIENCE = "wisefi-api";
	private final JwtEncoder encoder;
	private final Duration accessTokenLifetime;

	public JwtService(JwtEncoder encoder, @Value("${wisefi.jwt.access-token-ttl}") Duration accessTokenLifetime) {
		if (accessTokenLifetime.toSeconds() < 1) {
			throw new IllegalArgumentException("wisefi.jwt.access-token-ttl must be at least one second");
		}
		this.encoder = encoder;
		this.accessTokenLifetime = accessTokenLifetime.truncatedTo(ChronoUnit.SECONDS);
	}

	public Jwt issueAccessToken(AccountPrincipal account) {
		Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		var claims = JwtClaimsSet.builder()
				.issuer(ISSUER)
				.audience(List.of(AUDIENCE))
				.subject(Long.toString(account.userId()))
				.id(UUID.randomUUID().toString())
				.issuedAt(issuedAt)
				.expiresAt(issuedAt.plus(accessTokenLifetime))
				.claim("role", account.role())
				.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
	}
}
