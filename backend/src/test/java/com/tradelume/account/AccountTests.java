package com.tradelume.account;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class AccountTests extends ApiTest {

	private static final Map<String, String> PERSONAL = Map.of("type", "\"PERSONAL\"", "currency", "\"USD\"", "name",
			"\"Main\"", "broker", "\" Broker \"", "startBalance", "\"10000\"");

	private static final Map<String, String> DEMO = Map.of("type", "\"DEMO\"", "currency", "\"USC\"", "name",
			"\"Practice\"", "startBalance", "\"5000\"", "leverage", "500");

	private static final String RENAMED_DEMO = "{\"name\":\"Renamed\"}";

	private static final String CHANGED = "{\"name\":\"Changed\",\"broker\":null,\"startBalance\":\"0\"}";

	@Test
	void createsAndListsBothKinds() {
		UUID user = newUser();

		var personal = post(user, "/accounts", json(PERSONAL)).expect(201);
		var demo = post(user, "/accounts", json(DEMO)).expect(201);

		assertThat(personal.<String>json("$.broker")).isEqualTo("Broker");
		assertThat(personal.<String>json("$.startBalance")).isEqualTo("10000.00");
		assertThat(personal.<Object>json("$.leverage")).isNull();
		assertThat(demo.<String>json("$.currency")).isEqualTo("USC");
		assertThat(demo.<Integer>json("$.leverage")).isEqualTo(500);
		var list = get(user, "/accounts").expect(200);
		assertThat(list.<List<String>>json("$[*].type")).containsExactly("PERSONAL", "DEMO");
		assertThat(list.<List<String>>json("$[*].startBalance")).containsExactly("10000.00", "5000.00");
		assertThat(list.body()).doesNotContain("userId");
	}

	@Test
	void personalAccountCanBeInCents() {
		UUID user = newUser();
		assertThat(post(user, "/accounts", json(PERSONAL, "currency", "\"USC\"")).expect(201).<String>json("$.currency"))
			.isEqualTo("USC");
	}

	@Test
	void updatesAPersonalAccount() {
		UUID user = newUser();
		String id = create(user, PERSONAL);

		put(user, "/accounts/" + id, CHANGED).expect(200);

		var list = get(user, "/accounts");
		assertThat(list.<String>json("$[0].id")).isEqualTo(id);
		assertThat(list.<String>json("$[0].name")).isEqualTo("Changed");
		assertThat(list.<Object>json("$[0].broker")).isNull();
		assertThat(list.<String>json("$[0].startBalance")).isEqualTo("0.00");
		put(user, "/accounts/" + id, RENAMED_DEMO).expectInvalid("startBalance");
	}

	@Test
	void onlyTheNameOfADemoAccountCanChange() {
		UUID user = newUser();
		String id = create(user, DEMO);

		put(user, "/accounts/" + id, "{\"name\":\"X\",\"startBalance\":\"9000\"}").expectInvalid("startBalance");
		put(user, "/accounts/" + id, "{\"name\":\"X\",\"broker\":\"B\"}").expectInvalid("broker");
		put(user, "/accounts/" + id,
				"{\"name\":\"Renamed\",\"leverage\":2000,\"currency\":\"USD\",\"type\":\"PERSONAL\"}").expect(200);

		var list = get(user, "/accounts");
		assertThat(list.<String>json("$[0].name")).isEqualTo("Renamed");
		assertThat(list.<String>json("$[0].type")).isEqualTo("DEMO");
		assertThat(list.<String>json("$[0].currency")).isEqualTo("USC");
		assertThat(list.<Integer>json("$[0].leverage")).isEqualTo(500);
		assertThat(list.<String>json("$[0].startBalance")).isEqualTo("5000.00");
	}

	@ParameterizedTest
	@CsvSource({ "USD,10,100", "USD,1000,2000", "USD,10.01,333", "USC,1000,100", "USC,10000,2000" })
	void acceptsDemoChoicesWithinTheLimits(String currency, String balance, String leverage) {
		post(newUser(), "/accounts", json(DEMO, "currency", "\"" + currency + "\"", "startBalance",
				"\"" + balance + "\"", "leverage", leverage))
			.expect(201);
	}

	@ParameterizedTest
	@CsvSource({ "USD,9.99,500,startBalance", "USD,1000.01,500,startBalance", "USC,999.99,500,startBalance",
			"USC,10000.01,500,startBalance", "USD,100,99,leverage", "USD,100,2001,leverage", "USD,100,null,leverage",
			"USC,5000,-500,leverage" })
	void rejectsDemoChoicesOutsideTheLimits(String currency, String balance, String leverage, String field) {
		UUID user = newUser();
		post(user, "/accounts", json(DEMO, "currency", "\"" + currency + "\"", "startBalance", "\"" + balance + "\"",
				"leverage", leverage))
			.expectInvalid(field);
		assertThat(get(user, "/accounts").<List<?>>json("$")).isEmpty();
	}

	@Test
	void fieldsOfTheOtherKindAreRefused() {
		UUID user = newUser();
		post(user, "/accounts", json(PERSONAL, "leverage", "500")).expectInvalid("leverage");
		post(user, "/accounts", json(DEMO, "broker", "\"B\"")).expectInvalid("broker");
	}

	@Test
	void oneActiveDemoAccountPerCurrency() {
		UUID user = newUser();
		String cents = create(user, DEMO);

		post(user, "/accounts", json(DEMO)).expectProblem(409, "CONFLICT");
		post(user, "/accounts", json(DEMO, "currency", "\"USD\"", "startBalance", "\"100\"")).expect(201);
		post(newUser(), "/accounts", json(DEMO)).expect(201);

		delete(user, "/accounts/" + cents).expect(204);
		post(user, "/accounts", json(DEMO, "startBalance", "\"1000\"")).expect(201);
	}

	@RepeatedTest(5)
	void concurrentDemoCreationMakesOnlyOne() throws Exception {
		UUID user = newUser();
		CyclicBarrier barrier = new CyclicBarrier(2);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var results = IntStream.range(0, 2).mapToObj((i) -> executor.submit(() -> {
				barrier.await();
				return post(user, "/accounts", json(DEMO)).status();
			})).toList();
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(201, 409);
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void archivedAccountIsKeptButNotFound(boolean demo) {
		UUID user = newUser();
		String id = create(user, demo ? DEMO : PERSONAL);

		delete(user, "/accounts/" + id).expect(204);

		assertThat(get(user, "/accounts").<List<?>>json("$")).isEmpty();
		put(user, "/accounts/" + id, CHANGED).expectProblem(404, "NOT_FOUND");
		delete(user, "/accounts/" + id).expectProblem(404, "NOT_FOUND");
		assertThat(this.jdbc.sql("SELECT count(*) FROM accounts WHERE id = ? AND archived_at IS NOT NULL")
			.param(UUID.fromString(id))
			.query(Long.class)
			.single()).isOne();
	}

	@Test
	void hidesAccountsOfOtherUsers() {
		UUID owner = newUser();
		UUID other = newUser();
		String id = create(owner, PERSONAL);
		String demo = create(owner, DEMO);

		assertThat(get(other, "/accounts").expect(200).<List<?>>json("$")).isEmpty();
		var foreign = put(other, "/accounts/" + id, CHANGED);
		foreign.expectProblem(404, "NOT_FOUND");
		put(other, "/accounts/" + demo, CHANGED).expectProblem(404, "NOT_FOUND");
		delete(other, "/accounts/" + id).expectProblem(404, "NOT_FOUND");
		delete(other, "/accounts/" + demo).expectProblem(404, "NOT_FOUND");

		assertThat(foreign.body()).isEqualTo(put(other, "/accounts/" + UUID.randomUUID(), CHANGED).body());
		assertThat(get(owner, "/accounts").<List<String>>json("$[*].name")).containsExactly("Main", "Practice");
	}

	@Test
	void ignoresAUserIdInTheRequest() {
		UUID user = newUser();
		UUID other = newUser();

		post(user, "/accounts", json(PERSONAL, "userId", "\"" + other + "\"")).expect(201);

		assertThat(get(other, "/accounts").<List<?>>json("$")).isEmpty();
		assertThat(get(user, "/accounts").<List<?>>json("$")).hasSize(1);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			type         | null
			currency     | null
			name         | " "
			name         | null
			broker       | "a\\u0007"
			startBalance | "-0.01"
			startBalance | "1.001"
			startBalance | "10000000000000"
			startBalance | null
			""")
	void rejectsInvalidValues(String field, String value) {
		UUID user = newUser();
		post(user, "/accounts", json(PERSONAL, field, value)).expectInvalid(field);
		assertThat(get(user, "/accounts").<List<?>>json("$")).isEmpty();
	}

	@Test
	void acceptsTheLargestPersonalBalance() {
		UUID user = newUser();
		post(user, "/accounts", json(PERSONAL, "startBalance", "\"9999999999999.99\"")).expect(201);
		assertThat(get(user, "/accounts").<String>json("$[0].startBalance")).isEqualTo("9999999999999.99");
	}

	@Test
	void rejectsMalformedRequests() {
		UUID user = newUser();
		post(user, "/accounts", json(PERSONAL, "type", "\"LIVE\"")).expectProblem(400, "MALFORMED_REQUEST");
		post(user, "/accounts", json(PERSONAL, "currency", "\"EUR\"")).expectProblem(400, "MALFORMED_REQUEST");
		put(user, "/accounts/not-a-uuid", CHANGED).expectProblem(400, "MALFORMED_REQUEST");
	}

	@Test
	void needsAnExistingUser() {
		get(null, "/accounts").expectProblem(401, "UNAUTHORIZED");
		post(null, "/accounts", json(PERSONAL)).expectProblem(401, "UNAUTHORIZED");
		post(UUID.randomUUID(), "/accounts", json(PERSONAL)).expectProblem(401, "UNAUTHORIZED");
	}

	private String create(UUID user, Map<String, String> fields) {
		return post(user, "/accounts", json(fields)).expect(201).json("$.id");
	}

	private static String json(Map<String, String> base, String... changes) {
		Map<String, String> fields = new HashMap<>(base);
		for (int i = 0; i < changes.length; i += 2) {
			fields.put(changes[i], changes[i + 1]);
		}
		return fields.entrySet()
			.stream()
			.map((entry) -> "\"%s\":%s".formatted(entry.getKey(), entry.getValue()))
			.collect(Collectors.joining(",", "{", "}"));
	}

}
