package com.tradelume.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/** Error codes of the API contract (docs/API.md). */
public enum ErrorCode {

	VALIDATION_ERROR, MALFORMED_REQUEST, UNAUTHORIZED, PLAN_LIMIT_REACHED, REGISTRATION_CLOSED, NOT_FOUND, CONFLICT,
	RATE_LIMITED, INTERNAL_ERROR;

	static ErrorCode fromStatus(HttpStatusCode status) {
		if (status.is5xxServerError()) {
			return INTERNAL_ERROR;
		}
		return switch (HttpStatus.resolve(status.value())) {
			case UNAUTHORIZED -> UNAUTHORIZED;
			case NOT_FOUND -> NOT_FOUND;
			case CONFLICT -> CONFLICT;
			case TOO_MANY_REQUESTS -> RATE_LIMITED;
			case null, default -> MALFORMED_REQUEST;
		};
	}

}
