package com.goldtracker.common.error;

import org.springframework.http.HttpStatus;

/** An expected failure that is reported to the client with a contract error code. */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final ErrorCode code;

	public ApiException(HttpStatus status, ErrorCode code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	/** Also used for resources of other users, so that their existence is not revealed. */
	public static ApiException notFound(String message) {
		return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, message);
	}

	public static ApiException conflict(String message) {
		return new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, message);
	}

	public HttpStatus getStatus() {
		return this.status;
	}

	public ErrorCode getCode() {
		return this.code;
	}

}
