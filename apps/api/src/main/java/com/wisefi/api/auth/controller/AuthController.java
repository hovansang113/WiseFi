package com.wisefi.api.auth.controller;

import jakarta.validation.Valid;

import com.wisefi.api.auth.dto.request.LoginRequest;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.dto.response.LoginResponse;
import com.wisefi.api.auth.dto.response.RegisterResponse;
import com.wisefi.api.auth.service.AuthSessionService;
import com.wisefi.api.auth.service.LoginService;
import com.wisefi.api.auth.service.RegistrationService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	private final RegistrationService registrationService;
	private final LoginService loginService;
	private final AuthSessionService sessions;

	public AuthController(RegistrationService registrationService, LoginService loginService, AuthSessionService sessions) {
		this.registrationService = registrationService;
		this.loginService = loginService;
		this.sessions = sessions;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
		return registrationService.register(request);
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(loginService.login(request));
	}

	@GetMapping({"/session/student", "/session/teacher"})
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void verifySession() {
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void logout(@AuthenticationPrincipal Jwt token) {
		sessions.revoke(token.getTokenValue());
	}
}
