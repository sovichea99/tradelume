package com.goldtracker.auth;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

record LoginRequest(@NotBlank @Email @Size(max = 254) String email, @NotEmpty @MaxUtf8Bytes(72) String password) {

	LoginRequest {
		email = (email != null) ? email.strip().toLowerCase(Locale.ROOT) : null;
	}

	/** Keeps the password out of logs. */
	@Override
	public String toString() {
		return "LoginRequest";
	}

}
