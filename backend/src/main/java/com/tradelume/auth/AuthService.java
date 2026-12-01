package com.tradelume.auth;

import java.util.Optional;

import com.tradelume.common.error.ApiException;
import com.tradelume.common.error.ErrorCode;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Not transactional itself, so that no database connection is held while hashing passwords. */
@Service
class AuthService {

	private final UserService users;

	private final RefreshTokenService refreshTokens;

	private final AccessTokenService accessTokens;

	private final PasswordEncoder passwordEncoder;

	private final AuthProperties properties;

	private final String unknownUserHash;

	AuthService(UserService users, RefreshTokenService refreshTokens, AccessTokenService accessTokens,
			PasswordEncoder passwordEncoder, AuthProperties properties) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.accessTokens = accessTokens;
		this.passwordEncoder = passwordEncoder;
		this.properties = properties;
		this.unknownUserHash = passwordEncoder.encode("unknown user");
	}

	Session register(RegisterRequest request) {
		if (!this.properties.registrationOpen()) {
			throw new ApiException(HttpStatus.FORBIDDEN, ErrorCode.REGISTRATION_CLOSED,
					"Registration is closed. If you have an account, log in.");
		}
		User user = this.users.create(request.email(), this.passwordEncoder.encode(request.password()),
				request.displayName());
		return session(user, this.refreshTokens.startFamily(user.getId()));
	}

	Session login(LoginRequest request) {
		Optional<User> user = this.users.findByEmail(request.email());
		// Always hash, so that the response time does not reveal whether the email is registered.
		boolean matches = this.passwordEncoder.matches(request.password(),
				user.map(User::getPasswordHash).orElse(this.unknownUserHash));
		if (user.isEmpty() || !matches) {
			throw unauthorized("Invalid email or password.");
		}
		return session(user.get(), this.refreshTokens.startFamily(user.get().getId()));
	}

	Session refresh(String refreshToken) {
		return Optional.ofNullable(refreshToken)
			.flatMap(this.refreshTokens::rotate)
			.flatMap((rotation) -> this.users.findById(rotation.userId())
				.map((user) -> session(user, rotation.token())))
			.orElseThrow(() -> unauthorized("The session has ended. Log in again."));
	}

	void logout(String refreshToken) {
		if (refreshToken != null) {
			this.refreshTokens.revoke(refreshToken);
		}
	}

	private Session session(User user, String refreshToken) {
		return new Session(new AuthResponse(this.accessTokens.issue(user.getId()),
				this.properties.accessTtl().toSeconds(), AuthResponse.UserSummary.of(user)), refreshToken);
	}

	private static ApiException unauthorized(String message) {
		return new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, message);
	}

	record Session(AuthResponse response, String refreshToken) {
	}

}
