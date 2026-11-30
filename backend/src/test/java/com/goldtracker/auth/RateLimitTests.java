package com.goldtracker.auth;

import com.goldtracker.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureMockMvc
@AutoConfigureRestTestClient
@TestPropertySource(properties = { "app.auth.rate-limits.login.requests=2",
		"app.auth.rate-limits.register.requests=2", "app.auth.rate-limits.refresh.requests=2" })
class RateLimitTests extends IntegrationTest {

	@Autowired
	private RestTestClient client;

	@Test
	void limitsEachEndpointSeparately() {
		assertLimited("/login", HttpStatus.BAD_REQUEST);
		assertLimited("/register", HttpStatus.BAD_REQUEST);
		assertLimited("/refresh", HttpStatus.UNAUTHORIZED);
		post("/logout").expectStatus().isNoContent();
	}

	private void assertLimited(String path, HttpStatus allowed) {
		post(path).expectStatus().isEqualTo(allowed);
		post(path).expectStatus().isEqualTo(allowed);
		var response = post(path).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
		response.expectHeader().valueMatches(HttpHeaders.RETRY_AFTER, "[1-9]\\d*");
		response.expectBody().jsonPath("$.code").isEqualTo("RATE_LIMITED");
	}

	private RestTestClient.ResponseSpec post(String path) {
		return this.client.post()
			.uri("/api/v1/auth" + path)
			.header(HttpHeaders.CONTENT_TYPE, "application/json")
			.body("{}")
			.exchange();
	}

}
