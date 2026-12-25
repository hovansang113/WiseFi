package com.wisefi.api.user.controller;

import jakarta.validation.Valid;

import com.wisefi.api.user.dto.request.ChangePasswordRequest;
import com.wisefi.api.user.dto.request.UpdateProfileRequest;
import com.wisefi.api.user.dto.response.UserProfileResponse;
import com.wisefi.api.user.service.UserProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users/me")
public class UserProfileController {
	private final UserProfileService profileService;

	public UserProfileController(UserProfileService profileService) {
		this.profileService = profileService;
	}

	@GetMapping
	public UserProfileResponse getProfile(@AuthenticationPrincipal Jwt jwt) {
		return profileService.getProfile(requireUserId(jwt));
	}

	@PatchMapping
	public UserProfileResponse updateProfile(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody UpdateProfileRequest request
	) {
		return profileService.updateProfile(requireUserId(jwt), request);
	}

	@PostMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ChangePasswordRequest request
	) {
		profileService.changePassword(requireUserId(jwt), request);
	}

	private static long requireUserId(Jwt jwt) {
		if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
		}
		try {
			return Long.parseLong(jwt.getSubject());
		} catch (NumberFormatException exception) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.", exception);
		}
	}
}
