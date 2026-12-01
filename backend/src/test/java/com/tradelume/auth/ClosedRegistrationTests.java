package com.tradelume.auth;

import com.tradelume.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@AutoConfigureMockMvc
@AutoConfigureRestTestClient
@TestPropertySource(properties = "app.auth.registration-open=false")
class ClosedRegistrationTests extends IntegrationTest {

	private static final String EMAIL = "closed-registration@example.com";

	private static final String BODY = """
			{"email": "%s", "password": "correct horse", "displayName": "Test"}""";

	@Autowired
	private RestTestClient client;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void rejectsEveryoneTheSameAndStillLetsUsersLogIn() {
		refused(BODY.formatted(EMAIL));
		assertThat(users()).isZero();

		this.jdbc.sql("INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, 'Test')")
			.params(EMAIL, this.passwordEncoder.encode("correct horse"))
			.update();
		// Not a conflict, which would reveal that the email is registered.
		refused(BODY.formatted(EMAIL));
		assertThat(users()).isOne();
		post("/login", BODY.formatted(EMAIL)).expectStatus().isOk();
	}

	private void refused(String body) {
		post("/register", body).expectStatus()
			.isEqualTo(HttpStatus.FORBIDDEN)
			.expectHeader()
			.doesNotExist(HttpHeaders.SET_COOKIE)
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("REGISTRATION_CLOSED");
	}

	private long users() {
		return this.jdbc.sql("SELECT count(*) FROM users WHERE email = ?").param(EMAIL).query(Long.class).single();
	}

	private RestTestClient.ResponseSpec post(String path, String body) {
		return this.client.post()
			.uri("/api/v1/auth" + path)
			.header(HttpHeaders.CONTENT_TYPE, "application/json")
			.body(body)
			.exchange();
	}

}
