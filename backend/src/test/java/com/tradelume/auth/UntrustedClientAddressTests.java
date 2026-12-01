package com.tradelume.auth;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.tradelume.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/** Without a proxy the headers come from the client, so they must not count. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = { "spring.main.cloud-platform=kubernetes", "app.auth.rate-limits.login.requests=2" })
class UntrustedClientAddressTests extends IntegrationTest {

	@LocalServerPort
	private int port;

	@Test
	void ignoresWhatTheClientClaims() throws Exception {
		assertThat(login("198.51.100.1")).isEqualTo(400);
		assertThat(login("198.51.100.2")).isEqualTo(400);
		assertThat(login("198.51.100.3")).isEqualTo(429);
	}

	private int login(String client) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + "/api/v1/auth/login"))
			.header("Content-Type", "application/json")
			.header("CF-Connecting-IP", client)
			// Anyone can send this one.
			.header("X-Forwarded-For", "203.0.113." + (int) (Math.random() * 250))
			.POST(HttpRequest.BodyPublishers.ofString("{}"))
			.build();
		try (HttpClient http = HttpClient.newHttpClient()) {
			return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
		}
	}

}
