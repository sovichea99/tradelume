package com.tradelume.common.error;

import java.util.List;

import org.springframework.http.HttpStatus;

/** An expected failure that is reported to the client with a contract error code. */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final ErrorCode code;

	private final List<FieldError> errors;

	public ApiException(HttpStatus status, ErrorCode code, String message) {
		this(status, code, message, List.of());
	}

	private ApiException(HttpStatus status, ErrorCode code, String message, List<FieldError> errors) {
		super(message);
		this.status = status;
		this.code = code;
		this.errors = errors;
	}

	/** For rules that depend on more than one field or on stored data. */
	public static ApiException invalid(String field, String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, field + " " + message,
				List.of(new FieldError(field, message)));
	}

	/** Also used for resources of other users, so that their existence is not revealed. */
	public static ApiException notFound(String message) {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, message);
	}

	public static ApiException planLimit(String message) {
		return new ApiException(HttpStatus.FORBIDDEN, ErrorCode.PLAN_LIMIT_REACHED, message);
	}

	public static ApiException conflict(String message) {
		return new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, message);
	}

	public HttpStatus getStatus() {
		return this.status;
	}

	public List<FieldError> getErrors() {
		return this.errors;
	}

	public ErrorCode getCode() {
		return this.code;
	}

}
