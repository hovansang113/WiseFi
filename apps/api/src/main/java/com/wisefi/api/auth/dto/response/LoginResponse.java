package com.wisefi.api.auth.dto.response;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
	@Override
	public String toString() {
		return "LoginResponse";
	}
}
