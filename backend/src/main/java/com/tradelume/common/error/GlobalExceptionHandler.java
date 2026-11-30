package com.tradelume.common.error;

import java.net.URI;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.web.accept.InvalidApiVersionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Reports every error as RFC 9457 problem JSON with a {@code code}, as described in docs/API.md. */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private static final URI BLANK_TYPE = URI.create("about:blank");

	@ExceptionHandler
	@Nullable ResponseEntity<Object> handleApi(ApiException ex, WebRequest request) {
		if (ex.getCode() == ErrorCode.VALIDATION_ERROR) {
			return respondInvalid(ex, ex.getErrors(), new HttpHeaders(), ex.getStatus(), request);
		}
		return respond(ex, ex.getStatus(), ex.getCode(), ex.getMessage(), new HttpHeaders(), request);
	}

	@ExceptionHandler
	@Nullable ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		return respond(ex, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Authentication is required.", headers,
				request);
	}

	/** Leaves the decision (401 or 403) to Spring Security. */
	@ExceptionHandler
	void handleAccessDenied(AccessDeniedException ex) {
		throw ex;
	}

	@ExceptionHandler
	@Nullable ResponseEntity<Object> handleUnknownVersion(InvalidApiVersionException ex, WebRequest request) {
		return respond(ex, HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Unknown API version.", new HttpHeaders(),
				request);
	}

	@ExceptionHandler
	@Nullable ResponseEntity<Object> handleStaleVersion(OptimisticLockingFailureException ex, WebRequest request) {
		return respond(ex, HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The resource was changed by another request.",
				new HttpHeaders(), request);
	}

	@ExceptionHandler
	@Nullable ResponseEntity<Object> handleDuplicate(DuplicateKeyException ex, WebRequest request) {
		return respond(ex, HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The resource already exists.", new HttpHeaders(),
				request);
	}

	@ExceptionHandler
	@Nullable ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
		log.error("Unexpected error", ex);
		return respond(ex, HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
				"An unexpected error occurred.", new HttpHeaders(), request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return respond(ex, HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Not found.", headers, request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return respondInvalid(ex, fieldErrors(ex.getBindingResult()), headers, status, request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
			HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (status.is5xxServerError()) {
			return super.handleHandlerMethodValidationException(ex, headers, status, request);
		}
		List<FieldError> errors = ex.getParameterValidationResults().stream().flatMap((result) -> {
			String parameter = String.valueOf(result.getMethodParameter().getParameterName());
			return result.getResolvableErrors().stream().map((error) -> {
				String field = (error instanceof org.springframework.validation.FieldError fieldError)
						? fieldError.getField() : parameter;
				return new FieldError(field, String.valueOf(error.getDefaultMessage()));
			});
		}).toList();
		return respondInvalid(ex, errors, headers, status, request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, status, request);
		if (response != null && response.getBody() instanceof ProblemDetail problem) {
			if (status.is5xxServerError() && !(ex instanceof ApiException)) {
				log.error("Request failed with status {}", status.value(), ex);
			}
			complete(problem, ErrorCode.fromStatus(status));
		}
		return response;
	}

	private @Nullable ResponseEntity<Object> respond(Exception ex, HttpStatus status, ErrorCode code, String detail,
			HttpHeaders headers, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		complete(problem, code);
		return super.handleExceptionInternal(ex, problem, headers, status, request);
	}

	private @Nullable ResponseEntity<Object> respondInvalid(Exception ex, List<FieldError> errors,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle("Validation failed");
		problem.setProperty("errors", errors);
		complete(problem, ErrorCode.VALIDATION_ERROR);
		return super.handleExceptionInternal(ex, problem, headers, status, request);
	}

	private static void complete(ProblemDetail problem, ErrorCode code) {
		problem.setType(BLANK_TYPE);
		problem.setProperty("code", code.name());
	}

	private static List<FieldError> fieldErrors(BindingResult result) {
		return result.getAllErrors().stream().map((error) -> {
			String field = (error instanceof org.springframework.validation.FieldError fieldError)
					? fieldError.getField() : error.getObjectName();
			return new FieldError(field, String.valueOf(error.getDefaultMessage()));
		}).toList();
	}

}
