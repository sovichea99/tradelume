package com.tradelume.common;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.tradelume.IntegrationTest;
import com.tradelume.common.error.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

@AutoConfigureMockMvc
@AutoConfigureRestTestClient
@Import(ApiBasicsTests.ProbeController.class)
@WithMockUser
class ApiBasicsTests extends IntegrationTest {

	@Autowired
	private RestTestClient client;

	@Autowired
	private Clock clock;

	@Test
	void clockIsUtc() {
		assertThat(this.clock.getZone()).isEqualTo(ZoneOffset.UTC);
	}

	@Test
	void writesDecimalsAsPlainStringsAndInstantsAsIso() {
		this.client.get().uri("/api/v1/probe/values").exchange().expectStatus().isOk().expectBody().json("""
				{ "price": "2650.50", "large": "1000", "small": "0.00000001", "missing": null,
				  "time": "2026-11-30T08:00:00.250Z" }""");
	}

	@Test
	void readsDecimalsFromStringsAndIgnoresUnknownFields() {
		post("{ \"name\": \"a\", \"lot\": \"0.10\", \"pnl\": \"999\" }").expectStatus()
			.isOk()
			.expectBody()
			.json("{ \"name\": \"a\", \"lot\": \"0.10\" }");
	}

	@Test
	void reportsInvalidFields() {
		var body = problem(post("{ \"name\": \" \", \"lot\": \"0\" }"), HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		body.jsonPath("$.type").isEqualTo("about:blank");
		body.jsonPath("$.title").isEqualTo("Validation failed");
		body.jsonPath("$.errors.length()").isEqualTo(2);
		body.jsonPath("$.errors[?(@.field == 'lot')].message").isEqualTo("must be greater than 0");
		body.jsonPath("$.errors[?(@.field == 'name')].message").isEqualTo("must not be blank");
	}

	@Test
	void reportsInvalidQueryParameters() {
		var body = problem(get("/api/v1/probe/list?size=101"), HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		body.jsonPath("$.errors[0].field").isEqualTo("size");
	}

	@Test
	void reportsMalformedRequests() {
		problem(post("{ not json"), HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST").jsonPath("$.errors").doesNotExist();
		problem(post("{ \"name\": \"a\", \"lot\": \"abc\" }"), HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST");
		problem(get("/api/v1/probe/list?size=x"), HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST");
		problem(get("/api/v1/probe"), HttpStatus.METHOD_NOT_ALLOWED, "MALFORMED_REQUEST");
	}

	@Test
	void reportsFailuresWithTheirCode() {
		problem(get("/api/v1/probe/fail/not-found"), HttpStatus.NOT_FOUND, "NOT_FOUND").jsonPath("$.detail")
			.isEqualTo("Probe not found.");
		problem(get("/api/v1/probe/fail/conflict"), HttpStatus.CONFLICT, "CONFLICT");
		problem(get("/api/v1/probe/fail/stale"), HttpStatus.CONFLICT, "CONFLICT");
		problem(get("/api/v1/probe/fail/duplicate"), HttpStatus.CONFLICT, "CONFLICT").jsonPath("$.detail")
			.isEqualTo("The resource already exists.");
	}

	@Test
	void hidesDetailsOfUnexpectedErrors() {
		problem(get("/api/v1/probe/fail/unexpected"), HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR")
			.jsonPath("$.detail")
			.isEqualTo("An unexpected error occurred.");
	}

	@Test
	void unknownPathsAndVersionsAreNotFound() {
		problem(get("/api/v1/nothing"), HttpStatus.NOT_FOUND, "NOT_FOUND").jsonPath("$.detail").isEqualTo("Not found.");
		problem(get("/api/v2/probe/values"), HttpStatus.NOT_FOUND, "NOT_FOUND");
		problem(get("/api/abc/probe/values"), HttpStatus.NOT_FOUND, "NOT_FOUND");
		problem(get("/api/1/probe/values"), HttpStatus.NOT_FOUND, "NOT_FOUND");
		problem(get("/probe/values"), HttpStatus.NOT_FOUND, "NOT_FOUND");
	}

	@Test
	@WithAnonymousUser
	void rejectsAnonymousRequests() {
		get("/api/v1/probe/values").expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		problem(get("/api/v1/probe/values"), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
		problem(get("/api/v1/nothing"), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
		problem(get("/actuator"), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
	}

	@Test
	@WithAnonymousUser
	void healthIsPublic() {
		get("/actuator/health").expectStatus().isOk();
		get("/actuator/health/liveness").expectStatus().isOk();
		get("/actuator/health/readiness").expectStatus().isOk();
	}

	@Test
	@WithAnonymousUser
	void swaggerIsOffByDefault() {
		problem(get("/v3/api-docs"), HttpStatus.NOT_FOUND, "NOT_FOUND");
		problem(get("/swagger-ui/index.html"), HttpStatus.NOT_FOUND, "NOT_FOUND");
	}

	private RestTestClient.ResponseSpec get(String uri) {
		return this.client.get().uri(uri).exchange();
	}

	private RestTestClient.ResponseSpec post(String json) {
		return this.client.post()
			.uri("/api/v1/probe")
			.contentType(MediaType.APPLICATION_JSON)
			.body(json)
			.exchange();
	}

	private static RestTestClient.BodyContentSpec problem(RestTestClient.ResponseSpec response, HttpStatus status,
			String code) {
		var body = response.expectStatus()
			.isEqualTo(status)
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody();
		body.jsonPath("$.status").isEqualTo(status.value());
		body.jsonPath("$.code").isEqualTo(code);
		return body;
	}

	record Values(BigDecimal price, BigDecimal large, BigDecimal small, BigDecimal missing, Instant time) {
	}

	record ProbeRequest(@NotBlank String name, @NotNull @Positive BigDecimal lot) {
	}

	@RestController
	@RequestMapping(path = "/probe", version = "1")
	static class ProbeController {

		@GetMapping("/values")
		Values values() {
			return new Values(new BigDecimal("2650.50"), new BigDecimal("1E+3"), new BigDecimal("1E-8"), null,
					Instant.parse("2026-11-30T08:00:00.250Z"));
		}

		@PostMapping
		ProbeRequest echo(@Valid @RequestBody ProbeRequest request) {
			return request;
		}

		@GetMapping("/list")
		int list(@RequestParam @Max(100) int size) {
			return size;
		}

		@GetMapping("/fail/{kind}")
		void fail(@PathVariable String kind) {
			throw switch (kind) {
				case "not-found" -> ApiException.notFound("Probe not found.");
				case "conflict" -> ApiException.conflict("Probe conflict.");
				case "stale" -> new OptimisticLockingFailureException("internal detail");
				case "duplicate" -> new DuplicateKeyException("internal detail");
				default -> new IllegalStateException("internal detail");
			};
		}

	}

}
