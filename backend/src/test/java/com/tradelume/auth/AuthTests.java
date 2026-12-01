package com.tradelume.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.tradelume.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@AutoConfigureMockMvc
@AutoConfigureRestTestClient
class AuthTests extends IntegrationTest {

	private static final String PASSWORD = "correct horse";

	@Autowired
	private RestTestClient client;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private JwtEncoder encoder;

	@Test
	void registerCreatesUserAndSession() {
		String email = newEmail();
		Result result = register(email.toUpperCase(), PASSWORD);

		assertThat(result.status()).isEqualTo(201);
		assertThat(result.<String>json("$.user.email")).isEqualTo(email);
		assertThat(result.<String>json("$.user.displayName")).isEqualTo("Test");
		assertThat(result.<Integer>json("$.expiresIn")).isEqualTo(900);
		assertThat(result.body()).doesNotContainIgnoringCase("password");
		assertThat(accessStatus(result.accessToken())).isEqualTo(404);

		String hash = jdbc.sql("SELECT password_hash FROM users WHERE email = ?").param(email).query(String.class).single();
		assertThat(hash).startsWith("{bcrypt}");
	}

	@Test
	void refreshCookieIsProtectedAndOnlyItsHashIsStored() {
		ResponseCookie cookie = register(newEmail(), PASSWORD).cookie();

		assertThat(cookie.isHttpOnly()).isTrue();
		assertThat(cookie.isSecure()).isTrue();
		assertThat(cookie.getSameSite()).isEqualTo("Strict");
		assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
		assertThat(cookie.getMaxAge()).hasDays(30);
		assertThat(countByHash(cookie.getValue())).isZero();
		assertThat(countByHash(RefreshTokenService.hash(cookie.getValue()))).isOne();
	}

	@Test
	void registerRejectsDuplicateEmailInAnyCase() {
		String email = newEmail();
		register(email, PASSWORD);

		register(email.toUpperCase(), PASSWORD).assertProblem(HttpStatus.CONFLICT, "CONFLICT");
	}

	@Test
	void registerValidatesInput() {
		register("not-an-email", PASSWORD).assertProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		register(newEmail(), "1234567").assertProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		register(newEmail(), "a".repeat(73)).assertProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		// 25 characters, but 75 bytes
		register(newEmail(), "€".repeat(25)).assertProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		assertThat(register(newEmail(), "€".repeat(24)).status()).isEqualTo(201);

		post("/register", null, "{}").assertProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		post("/register", null, "{\"email\":\"%s\",\"password\":\"%s\",\"displayName\":\"a\\u0000b\"}"
			.formatted(newEmail(), PASSWORD)).assertProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
	}

	@Test
	void loginWorksInAnyCase() {
		String email = newEmail();
		register(email, PASSWORD);

		Result result = login(email.toUpperCase(), PASSWORD);

		assertThat(result.status()).isEqualTo(200);
		assertThat(accessStatus(result.accessToken())).isEqualTo(404);
	}

	@Test
	void loginDoesNotRevealWhetherTheEmailExists() {
		String email = newEmail();
		register(email, PASSWORD);

		Result wrongPassword = login(email, "wrong password");
		Result unknownEmail = login(newEmail(), PASSWORD);

		wrongPassword.assertProblem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
		assertThat(unknownEmail.status()).isEqualTo(wrongPassword.status());
		assertThat(unknownEmail.body()).isEqualTo(wrongPassword.body());
		assertThat(unknownEmail.cookie()).isNull();
	}

	@Test
	void refreshReplacesTheToken() {
		Result first = register(newEmail(), PASSWORD);

		Result second = refresh(first.refreshToken());

		assertThat(second.status()).isEqualTo(200);
		assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
		assertThat(second.<String>json("$.user.id")).isEqualTo(first.<String>json("$.user.id"));
		assertThat(accessStatus(second.accessToken())).isEqualTo(404);
		assertThat(refresh(second.refreshToken()).status()).isEqualTo(200);
	}

	@Test
	void reuseRevokesTheWholeFamilyButNotOtherSessions() {
		String email = newEmail();
		Result first = register(email, PASSWORD);
		Result otherSession = login(email, PASSWORD);
		Result second = refresh(first.refreshToken());

		refresh(first.refreshToken()).assertProblem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");

		assertThat(refresh(second.refreshToken()).status()).isEqualTo(401);
		assertThat(refresh(otherSession.refreshToken()).status()).isEqualTo(200);
	}

	@Test
	void refreshRejectsMissingUnknownAndExpiredTokens() {
		refresh(null).assertProblem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
		refresh("unknown").assertProblem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");

		String token = register(newEmail(), PASSWORD).refreshToken();
		jdbc.sql("UPDATE refresh_tokens SET expires_at = now() - interval '1 second' WHERE token_hash = ?")
			.param(RefreshTokenService.hash(token))
			.update();
		refresh(token).assertProblem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
	}

	@RepeatedTest(10)
	void onlyOneOfTwoConcurrentRefreshesSucceeds() throws Exception {
		Result session = register(newEmail(), PASSWORD);

		List<Integer> statuses = concurrently(() -> refresh(session.refreshToken()).status(),
				() -> refresh(session.refreshToken()).status());

		assertThat(statuses).containsExactlyInAnyOrder(200, 401);
		assertThat(activeTokens(session)).isZero();
	}

	@RepeatedTest(10)
	void reuseDuringARefreshLeavesNoActiveToken() throws Exception {
		Result session = register(newEmail(), PASSWORD);
		String current = refresh(session.refreshToken()).refreshToken();

		concurrently(() -> refresh(current).status(), () -> refresh(session.refreshToken()).status());

		assertThat(activeTokens(session)).isZero();
	}

	@Test
	void logoutEndsTheSessionAndClearsTheCookie() {
		Result session = register(newEmail(), PASSWORD);

		Result logout = post("/logout", session.refreshToken(), null);

		assertThat(logout.status()).isEqualTo(204);
		assertThat(logout.cookie().getValue()).isEmpty();
		assertThat(logout.cookie().getMaxAge()).isZero();
		assertThat(logout.cookie().getPath()).isEqualTo("/api/v1/auth");
		assertThat(refresh(session.refreshToken()).status()).isEqualTo(401);
	}

	@Test
	void logoutWithoutSessionSucceeds() {
		assertThat(post("/logout", null, null).status()).isEqualTo(204);
		assertThat(post("/logout", "unknown", null).status()).isEqualTo(204);
	}

	@Test
	void rejectsExpiredForgedAndForeignAccessTokens() {
		Instant now = Instant.now();
		JwtEncoder otherKey = NimbusJwtEncoder
			.withSecretKey(JwtConfig.key(new AuthProperties("another-secret-with-at-least-32-bytes-0123",
					null, null, true, true, null)))
			.algorithm(MacAlgorithm.HS256)
			.build();

		assertThat(accessStatus(token(this.encoder, JwtConfig.ISSUER, now.plusSeconds(60)))).isEqualTo(404);
		assertThat(accessStatus(token(this.encoder, JwtConfig.ISSUER, now.minusSeconds(2)))).isEqualTo(401);
		assertThat(accessStatus(token(this.encoder, "someone-else", now.plusSeconds(60)))).isEqualTo(401);
		assertThat(accessStatus(token(otherKey, JwtConfig.ISSUER, now.plusSeconds(60)))).isEqualTo(401);
		assertThat(accessStatus(unsigned(now.plusSeconds(60)))).isEqualTo(401);
		assertThat(accessStatus("garbage")).isEqualTo(401);
	}

	@Test
	void invalidAccessTokenGetsProblemJson() {
		client.get()
			.uri("/api/v1/nothing")
			.header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("UNAUTHORIZED");
	}

	@Test
	void expiredAccessTokenDoesNotBlockRefresh() {
		String token = register(newEmail(), PASSWORD).refreshToken();

		client.post()
			.uri("/api/v1/auth/refresh")
			.header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
			.cookie(AuthController.REFRESH_COOKIE, token)
			.exchange()
			.expectStatus()
			.isOk();
	}

	private Result register(String email, String password) {
		return post("/register", null, "{\"email\":\"%s\",\"password\":\"%s\",\"displayName\":\" Test \"}"
			.formatted(email, password));
	}

	private Result login(String email, String password) {
		return post("/login", null, "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
	}

	private Result refresh(String token) {
		return post("/refresh", token, null);
	}

	private Result post(String path, String refreshToken, String json) {
		var request = client.post().uri("/api/v1/auth" + path);
		if (refreshToken != null) {
			request.cookie(AuthController.REFRESH_COOKIE, refreshToken);
		}
		var response = ((json != null) ? request.contentType(MediaType.APPLICATION_JSON).body(json) : request)
			.exchange()
			.expectBody()
			.returnResult();
		byte[] body = response.getResponseBodyContent();
		return new Result(response.getStatus().value(),
				(body != null) ? new String(body, StandardCharsets.UTF_8) : "",
				response.getResponseCookies().getFirst(AuthController.REFRESH_COOKIE));
	}

	/** 404 means the token was accepted: the path does not exist, but it needs authentication. */
	private int accessStatus(String accessToken) {
		return client.get()
			.uri("/api/v1/nothing")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
			.exchange()
			.expectBody()
			.returnResult()
			.getStatus()
			.value();
	}

	private long countByHash(String hash) {
		return jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE token_hash = ?").param(hash).query(Long.class).single();
	}

	private long activeTokens(Result session) {
		return jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL")
			.param(UUID.fromString(session.json("$.user.id")))
			.query(Long.class)
			.single();
	}

	private static List<Integer> concurrently(Callable<Integer> first, Callable<Integer> second) throws Exception {
		CyclicBarrier barrier = new CyclicBarrier(2);
		try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
			Future<Integer> one = executor.submit(() -> {
				barrier.await();
				return first.call();
			});
			Future<Integer> two = executor.submit(() -> {
				barrier.await();
				return second.call();
			});
			return List.of(one.get(), two.get());
		}
	}

	private static String token(JwtEncoder encoder, String issuer, Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(issuer)
			.subject(UUID.randomUUID().toString())
			.issuedAt(expiresAt.minusSeconds(900))
			.expiresAt(expiresAt)
			.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

	private static String unsigned(Instant expiresAt) {
		var base64 = java.util.Base64.getUrlEncoder().withoutPadding();
		String payload = "{\"iss\":\"%s\",\"sub\":\"x\",\"exp\":%d}".formatted(JwtConfig.ISSUER,
				expiresAt.getEpochSecond());
		return base64.encodeToString("{\"alg\":\"none\"}".getBytes()) + "." + base64.encodeToString(payload.getBytes())
				+ ".";
	}

	private static String newEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

	private record Result(int status, String body, ResponseCookie cookie) {

		<T> T json(String path) {
			return JsonPath.read(this.body, path);
		}

		String accessToken() {
			return json("$.accessToken");
		}

		String refreshToken() {
			return this.cookie.getValue();
		}

		void assertProblem(HttpStatus expected, String code) {
			assertThat(this.status).isEqualTo(expected.value());
			assertThat(this.<String>json("$.code")).isEqualTo(code);
		}

	}

}
