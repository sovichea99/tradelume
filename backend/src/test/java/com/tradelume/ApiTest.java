package com.tradelume;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/** Base class for tests that call the API as one or more users. */
@AutoConfigureMockMvc
@AutoConfigureRestTestClient
public abstract class ApiTest extends IntegrationTest {

	@Autowired
	protected RestTestClient client;

	@Autowired
	protected JdbcClient jdbc;

	@Autowired
	private JwtEncoder encoder;

	protected UUID newUser() {
		return this.jdbc.sql("INSERT INTO users (email, password_hash, display_name) VALUES (?, 'x', 'Test') RETURNING id")
			.param(UUID.randomUUID() + "@example.com")
			.query(UUID.class)
			.single();
	}

	protected Response get(UUID user, String path) {
		return call(HttpMethod.GET, user, path, null);
	}

	protected Response post(UUID user, String path, String json) {
		return call(HttpMethod.POST, user, path, json);
	}

	protected Response put(UUID user, String path, String json) {
		return call(HttpMethod.PUT, user, path, json);
	}

	protected Response delete(UUID user, String path) {
		return call(HttpMethod.DELETE, user, path, null);
	}

	/** A null user sends no token. */
	private Response call(HttpMethod method, UUID user, String path, String json) {
		var request = this.client.method(method).uri("/api/v1" + path);
		if (user != null) {
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(user));
		}
		if (json != null) {
			request.contentType(MediaType.APPLICATION_JSON).body(json);
		}
		var result = request.exchange().expectBody().returnResult();
		byte[] body = result.getResponseBodyContent();
		return new Response(result.getStatus().value(), (body != null) ? new String(body, StandardCharsets.UTF_8) : "");
	}

	protected String token(UUID user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer("tradelume")
			.subject(user.toString())
			.issuedAt(now)
			.expiresAt(now.plusSeconds(60))
			.build();
		return this.encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

	protected record Response(int status, String body) {

		public <T> T json(String path) {
			return JsonPath.read(this.body, path);
		}

		public Response expect(int expected) {
			assertThat(this.status).as(this.body).isEqualTo(expected);
			return this;
		}

		public void expectProblem(int expected, String code) {
			expect(expected);
			assertThat(this.<String>json("$.code")).isEqualTo(code);
		}

		public void expectInvalid(String field) {
			expectProblem(400, "VALIDATION_ERROR");
			assertThat(this.<java.util.List<String>>json("$.errors[*].field")).contains(field);
		}

	}

}
