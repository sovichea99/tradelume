package com.goldtracker.auth;

import java.util.UUID;

import com.goldtracker.user.User;

record AuthResponse(String accessToken, long expiresIn, UserSummary user) {

	record UserSummary(UUID id, String email, String displayName) {

		static UserSummary of(User user) {
			return new UserSummary(user.getId(), user.getEmail(), user.getDisplayName());
		}

	}

}
