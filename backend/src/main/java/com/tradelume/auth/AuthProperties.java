package com.tradelume.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.auth")
record AuthProperties(String jwtSecret, Duration accessTtl, Duration refreshTtl, boolean cookieSecure,
		boolean registrationOpen, RateLimits rateLimits) {

	record RateLimits(Limit login, Limit register, Limit refresh) {
	}

	record Limit(int requests, Duration period) {
	}

	/** Keeps the secret out of logs. */
	@Override
	public String toString() {
		return "AuthProperties";
	}

}
