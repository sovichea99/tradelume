package com.tradelume.user;

import java.util.UUID;

import com.tradelume.common.security.CurrentUserId;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/me", version = "1")
class SettingsController {

	private final UserService users;

	SettingsController(UserService users) {
		this.users = users;
	}

	@GetMapping
	SettingsResponse get(@CurrentUserId UUID userId) {
		return SettingsResponse.of(this.users.get(userId));
	}

	@PutMapping
	SettingsResponse update(@CurrentUserId UUID userId, @Valid @RequestBody UpdateSettingsRequest request) {
		return SettingsResponse.of(this.users.updateSettings(userId, request));
	}

}
