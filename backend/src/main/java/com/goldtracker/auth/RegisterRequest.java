package com.goldtracker.auth;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record RegisterRequest(@NotBlank @Email @Size(max = 254) String email,
		@NotNull @Size(min = 8, message = "must be at least 8 characters") @MaxUtf8Bytes(72) String password,
		@NotBlank @Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String displayName) {

	RegisterRequest {
		email = (email != null) ? email.strip().toLowerCase(Locale.ROOT) : null;
		displayName = (displayName != null) ? displayName.strip() : null;
	}

	/** Keeps the password out of logs. */
	@Override
	public String toString() {
		return "RegisterRequest";
	}

}
