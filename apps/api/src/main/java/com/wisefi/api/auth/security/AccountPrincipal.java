package com.wisefi.api.auth.security;

import java.util.List;

import com.wisefi.api.user.entity.UserEntity;
import org.springframework.security.core.userdetails.User;

public class AccountPrincipal extends User {
	private final long userId;
	private final String role;

	AccountPrincipal(UserEntity account) {
		super(account.getEmail(), account.getPasswordHash(), List.of());
		this.userId = account.getId();
		this.role = account.getRole();
	}

	public long userId() {
		return userId;
	}

	public String role() {
		return role;
	}
}
