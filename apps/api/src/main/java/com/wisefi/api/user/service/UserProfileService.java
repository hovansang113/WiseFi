package com.wisefi.api.user.service;

import java.util.List;
import java.util.Map;

import com.wisefi.api.auth.service.AuthSessionService;
import com.wisefi.api.user.dto.request.ChangePasswordRequest;
import com.wisefi.api.user.dto.request.UpdateProfileRequest;
import com.wisefi.api.user.dto.response.UserProfileResponse;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserProfileService {
	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final AuthSessionService sessions;

	public UserProfileService(UserRepository users, PasswordEncoder passwordEncoder, AuthSessionService sessions) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.sessions = sessions;
	}

	@Transactional(readOnly = true)
	public UserProfileResponse getProfile(long userId) {
		return toResponse(requireActiveUser(userId));
	}

	@Transactional
	public UserProfileResponse updateProfile(long userId, UpdateProfileRequest request) {
		UserEntity account = requireActiveUser(userId);
		account.updateFullName(request.fullName());
		UserEntity saved = users.saveAndFlush(account);
		return toResponse(saved);
	}

	@Transactional
	public void changePassword(long userId, ChangePasswordRequest request) {
		UserEntity account = requireActiveUser(userId);
		if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
			throw fieldError("currentPassword", "CURRENT_PASSWORD_INCORRECT", "Current password is incorrect.");
		}
		if (!request.newPassword().equals(request.confirmPassword())) {
			throw fieldError("confirmPassword", "PASSWORD_CONFIRMATION_MISMATCH",
					"Password confirmation does not match.");
		}
		if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
			throw fieldError("newPassword", "NEW_PASSWORD_SAME_AS_CURRENT",
					"New password must differ from current password.");
		}

		account.updatePasswordHash(passwordEncoder.encode(request.newPassword()));
		users.saveAndFlush(account);
		sessions.revokeAll(userId);
	}

	private UserEntity requireActiveUser(long userId) {
		return users.findById(userId)
				.filter(account -> "active".equals(account.getStatus()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User account not found."));
	}

	private static UserProfileResponse toResponse(UserEntity account) {
		return new UserProfileResponse(account.getId(), account.getFullName(), account.getEmail(), account.getRole());
	}

	private static ErrorResponseException fieldError(String field, String code, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
		problem.setProperty("invalidFields", List.of(field));
		problem.setProperty("fieldErrors", Map.of(field, code));
		return new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
	}
}
