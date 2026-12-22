package com.wisefi.api.auth.service;

import java.time.Duration;

import com.wisefi.api.auth.dto.request.LoginRequest;
import com.wisefi.api.auth.dto.response.LoginResponse;
import com.wisefi.api.auth.security.AccountPrincipal;
import com.wisefi.api.auth.security.JwtService;
import com.wisefi.api.auth.service.AuthSessionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginService {
	private final AuthenticationManager authenticationManager;
	private final JwtService jwt;
	private final AuthSessionService sessions;

	public LoginService(AuthenticationManager authenticationManager, JwtService jwt, AuthSessionService sessions) {
		this.authenticationManager = authenticationManager;
		this.jwt = jwt;
		this.sessions = sessions;
	}

	public LoginResponse login(LoginRequest request) {
		AccountPrincipal account;
		try {
			var credentials = UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password());
			account = (AccountPrincipal) authenticationManager.authenticate(credentials).getPrincipal();
		} catch (BadCredentialsException exception) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.", exception);
		}

		if (request.portal() != null && !request.portal().equals(account.role())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account cannot access this portal.");
		}

		var token = jwt.issueAccessToken(account);
		sessions.open(account.userId(), token.getTokenValue(), token.getExpiresAt());
		long expiresIn = Duration.between(token.getIssuedAt(), token.getExpiresAt()).toSeconds();
		return new LoginResponse(token.getTokenValue(), "Bearer", expiresIn);
	}
}
