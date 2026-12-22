package com.wisefi.api.auth.security;

import com.wisefi.api.auth.service.AuthSessionService;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class ActiveSessionValidator implements OAuth2TokenValidator<Jwt> {
	private final AuthSessionService sessions;

	public ActiveSessionValidator(AuthSessionService sessions) {
		this.sessions = sessions;
	}

	@Override
	public OAuth2TokenValidatorResult validate(Jwt jwt) {
		if (sessions.isActive(jwt.getTokenValue(), jwt.getClaimAsString("role"))) {
			return OAuth2TokenValidatorResult.success();
		}
		return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Access token is inactive", null));
	}
}
