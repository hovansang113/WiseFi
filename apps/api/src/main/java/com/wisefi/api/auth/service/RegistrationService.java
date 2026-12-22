package com.wisefi.api.auth.service;

import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.dto.response.RegisterResponse;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistrationService {
	private static final String PUBLIC_REGISTRATION_ROLE = "student";

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;

	public RegistrationService(UserRepository users, PasswordEncoder passwordEncoder) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
	}

	public RegisterResponse register(RegisterRequest request) {
		String passwordHash = passwordEncoder.encode(request.password());
		var account = new UserEntity(request.fullName(), request.email(), passwordHash, PUBLIC_REGISTRATION_ROLE);
		try {
			UserEntity saved = users.saveAndFlush(account);
			return new RegisterResponse(saved.getId(), saved.getFullName(), saved.getEmail(), saved.getRole());
		} catch (DataIntegrityViolationException exception) {
			// On a new user insert, the database generates the ID and email is the only user-supplied unique value.
			if (exception.getCause() instanceof ConstraintViolationException violation
					&& violation.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered.", exception);
			}
			throw exception;
		}
	}
}
