package com.goldtracker.auth;

import java.time.Duration;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/auth", version = "1")
@SecurityRequirements
class AuthController {

	static final String REFRESH_COOKIE = "refresh_token";

	private static final String COOKIE_PATH = "/api/v1/auth";

	private final AuthService auth;

	private final AuthProperties properties;

	AuthController(AuthService auth, AuthProperties properties) {
		this.auth = auth;
		this.properties = properties;
	}

	@PostMapping("/register")
	ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		return respond(HttpStatus.CREATED, this.auth.register(request));
	}

	@PostMapping("/login")
	ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
		return respond(HttpStatus.OK, this.auth.login(request));
	}

	@PostMapping("/refresh")
	ResponseEntity<AuthResponse> refresh(
			@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
		return respond(HttpStatus.OK, this.auth.refresh(refreshToken));
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
		this.auth.logout(refreshToken);
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
	}

	private ResponseEntity<AuthResponse> respond(HttpStatus status, AuthService.Session session) {
		return ResponseEntity.status(status)
			.header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), this.properties.refreshTtl()))
			.body(session.response());
	}

	private String cookie(String value, Duration maxAge) {
		return ResponseCookie.from(REFRESH_COOKIE, value)
			.httpOnly(true)
			.secure(this.properties.cookieSecure())
			.sameSite("Strict")
			.path(COOKIE_PATH)
			.maxAge(maxAge)
			.build()
			.toString();
	}

}
