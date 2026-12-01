package com.tradelume.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
class TagTests extends ApiTest {

	private UUID user;

	private String account;

	@BeforeEach
	void createUser() {
		this.user = newUser();
		this.account = post(this.user, "/accounts",
				"{\"type\":\"PERSONAL\",\"currency\":\"USD\",\"name\":\"A\",\"startBalance\":\"1000\"}")
			.expect(201)
			.json("$.id");
	}

	@Test
	void createsListsRenamesAndDeletes() {
		String mistake = tag("MISTAKE", "Late entry");
		String second = tag("SETUP", "pullback");
		tag("SETUP", " Breakout ");

		var list = get(this.user, "/tags").expect(200);
		assertThat(list.<List<String>>json("$[*].name")).containsExactly("Breakout", "pullback", "Late entry");
		assertThat(list.<List<String>>json("$[*].type")).containsExactly("SETUP", "SETUP", "MISTAKE");
		assertThat(list.<List<Integer>>json("$[*].tradeCount")).containsExactly(0, 0, 0);

		var renamed = put(this.user, "/tags/" + second, "{\"name\":\"Pullback\",\"type\":\"MISTAKE\"}").expect(200);
		assertThat(renamed.<String>json("$.name")).isEqualTo("Pullback");
		assertThat(renamed.<String>json("$.type")).isEqualTo("SETUP");
		delete(this.user, "/tags/" + mistake).expect(204);
		delete(this.user, "/tags/" + mistake).expectProblem(404, "NOT_FOUND");
		assertThat(get(this.user, "/tags").<List<String>>json("$[*].name")).containsExactly("Breakout", "Pullback");
	}

	@Test
	void namesAreUniquePerTypeInAnyCase() {
		tag("SETUP", "Breakout");
		post(this.user, "/tags", "{\"type\":\"SETUP\",\"name\":\"BREAKOUT\"}").expectProblem(409, "CONFLICT");
		tag("MISTAKE", "Breakout");
		String other = tag("SETUP", "Other");
		put(this.user, "/tags/" + other, "{\"name\":\"breakout\"}").expectProblem(409, "CONFLICT");
		put(this.user, "/tags/" + other, "{\"name\":\"OTHER\"}").expect(200);
		createUser();
		tag("SETUP", "Breakout");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			type | null    | "A"
			name | "SETUP" | " "
			name | "SETUP" | null
			name | "SETUP" | "a\\u0007"
			name | "SETUP" | "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
			""")
	void rejectsInvalidValues(String field, String type, String name) {
		post(this.user, "/tags", "{\"type\":%s,\"name\":%s}".formatted(type, name)).expectInvalid(field);
		assertThat(get(this.user, "/tags").<List<?>>json("$")).isEmpty();
	}

	@Test
	void hasALimit() throws Exception {
		this.jdbc.sql("INSERT INTO tags (user_id, type, name) SELECT ?, 'SETUP', 'tag ' || n FROM generate_series(1, 99) n").param(this.user).update();
		CyclicBarrier barrier = new CyclicBarrier(4);
		try (var executor = Executors.newFixedThreadPool(4)) {
			var results = IntStream.range(0, 4).mapToObj((i) -> executor.submit(() -> {
				barrier.await();
				return post(this.user, "/tags", "{\"type\":\"MISTAKE\",\"name\":\"new " + i + "\"}").status();
			})).toList();
			List<Integer> statuses = new ArrayList<>();
			for (var result : results) {
				statuses.add(result.get());
			}
			assertThat(statuses).containsExactlyInAnyOrder(201, 409, 409, 409);
		}
	}

	@Test
	void tradesHaveTags() {
		String setup = tag("SETUP", "Breakout");
		String mistake = tag("MISTAKE", "Late entry");
		var created = trade(setup, mistake).expect(201);
		String id = created.json("$.id");
		assertThat(created.<List<String>>json("$.tags[*].name")).containsExactly("Breakout", "Late entry");
		assertThat(created.<List<String>>json("$.tags[*].type")).containsExactly("SETUP", "MISTAKE");
		assertThat(get(this.user, "/trades/" + id).<List<String>>json("$.tags[*].id")).containsExactly(setup, mistake);
		assertThat(get(this.user, "/trades").<List<String>>json("$.items[0].tags[*].id")).containsExactly(setup, mistake);

		var updated = update(id, 0, mistake).expect(200);
		assertThat(updated.<List<String>>json("$.tags[*].id")).containsExactly(mistake);
		assertThat(updated.<Integer>json("$.version")).isOne();
		update(id, 0, setup).expectProblem(409, "CONFLICT");
		assertThat(get(this.user, "/trades/" + id).<List<String>>json("$.tags[*].id")).containsExactly(mistake);
		assertThat(update(id, 1).expect(200).<List<?>>json("$.tags")).isEmpty();
	}

	@Test
	void countsTrades() {
		String tag = tag("SETUP", "Breakout");
		trade(tag).expect(201);
		String deleted = trade(tag).json("$.id");
		trade().expect(201);
		assertThat(get(this.user, "/tags").<Integer>json("$[0].tradeCount")).isEqualTo(2);
		delete(this.user, "/trades/" + deleted).expect(204);
		assertThat(get(this.user, "/tags").<Integer>json("$[0].tradeCount")).isOne();
	}

	@Test
	void deletingATagKeepsTheTradesAndTheirVersion() {
		String tag = tag("SETUP", "Breakout");
		String kept = tag("SETUP", "Kept");
		String id = trade(tag, kept).json("$.id");
		put(this.user, "/tags/" + kept, "{\"name\":\"Renamed\"}").expect(200);
		delete(this.user, "/tags/" + tag).expect(204);
		var trade = get(this.user, "/trades/" + id).expect(200);
		assertThat(trade.<List<String>>json("$.tags[*].name")).containsExactly("Renamed");
		assertThat(trade.<Integer>json("$.version")).isZero();
		update(id, 0, tag).expectInvalid("tagIds");
		assertThat(get(this.user, "/trades/" + id).<Integer>json("$.version")).isZero();
	}

	@Test
	void filtersByTag() {
		String tag = tag("SETUP", "Breakout");
		String unused = tag("SETUP", "Unused");
		String id = trade(tag).json("$.id");
		trade().expect(201);
		assertThat(get(this.user, "/trades?tagId=" + tag).<List<String>>json("$.items[*].id")).containsExactly(id);
		assertThat(get(this.user, "/trades?tagId=" + tag + "&status=CLOSED").<Integer>json("$.total")).isZero();
		assertThat(get(this.user, "/trades?tagId=" + unused).<Integer>json("$.total")).isZero();
		get(this.user, "/trades?tagId=" + UUID.randomUUID()).expectProblem(404, "NOT_FOUND");
		get(this.user, "/trades?tagId=x").expectProblem(400, "MALFORMED_REQUEST");
	}

	@Test
	void atMostTenPerTrade() {
		String[] ids = IntStream.range(0, 11).mapToObj((i) -> tag("SETUP", "tag " + i)).toArray(String[]::new);
		trade(ids).expectInvalid("tagIds");
		trade(java.util.Arrays.copyOf(ids, 10)).expect(201);
		// The same one twice counts once
		assertThat(trade(ids[0], ids[0]).expect(201).<List<?>>json("$.tags")).hasSize(1);
		assertThat(post(this.user, "/trades", body("\"tagIds\":[null]")).status()).isEqualTo(400);
		post(this.user, "/trades", body("\"tagIds\":[\"x\"]")).expectProblem(400, "MALFORMED_REQUEST");
		post(this.user, "/trades", body("\"tagIds\":null")).expect(201);
	}

	@Test
	void hidesTagsOfOtherUsers() {
		String tag = tag("SETUP", "Breakout");
		UUID owner = this.user;
		createUser();

		assertThat(get(this.user, "/tags").<List<?>>json("$")).isEmpty();
		put(this.user, "/tags/" + tag, "{\"name\":\"Mine\"}").expectProblem(404, "NOT_FOUND");
		delete(this.user, "/tags/" + tag).expectProblem(404, "NOT_FOUND");
		get(this.user, "/trades?tagId=" + tag).expectProblem(404, "NOT_FOUND");
		// An unknown tag and a foreign one look the same
		assertThat(trade(tag).body()).isEqualTo(trade(UUID.randomUUID().toString()).body());
		trade(tag).expectInvalid("tagIds");
		assertThat(get(this.user, "/trades").<Integer>json("$.total")).isZero();
		assertThat(get(owner, "/tags").<List<String>>json("$[*].name")).containsExactly("Breakout");
	}

	@Test
	void needsAuthentication() {
		get(null, "/tags").expectProblem(401, "UNAUTHORIZED");
		post(null, "/tags", "{}").expectProblem(401, "UNAUTHORIZED");
		post(UUID.randomUUID(), "/tags", "{\"type\":\"SETUP\",\"name\":\"A\"}").expectProblem(401, "UNAUTHORIZED");
	}

	@RepeatedTest(10)
	void savingATradeWhileItsTagIsDeletedNeverFailsBadly() throws Exception {
		String tag = tag("SETUP", "Breakout");
		String id = trade().json("$.id");
		CyclicBarrier barrier = new CyclicBarrier(2);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var save = executor.submit(() -> {
				barrier.await();
				return update(id, 0, tag).status();
			});
			var delete = executor.submit(() -> {
				barrier.await();
				return delete(this.user, "/tags/" + tag).status();
			});
			assertThat(save.get()).isIn(200, 400);
			assertThat(delete.get()).isEqualTo(204);
		}
		assertThat(get(this.user, "/trades/" + id).<List<?>>json("$.tags")).isEmpty();
	}

	private String tag(String type, String name) {
		return post(this.user, "/tags", "{\"type\":\"%s\",\"name\":\"%s\"}".formatted(type, name)).expect(201).json("$.id");
	}

	private Response trade(String... tagIds) {
		return post(this.user, "/trades", body(ids(tagIds)));
	}

	private Response update(String id, int version, String... tagIds) {
		return put(this.user, "/trades/" + id, body("\"version\":" + version + "," + ids(tagIds)));
	}

	private static String ids(String... tagIds) {
		return "\"tagIds\":[" + String.join(",", java.util.Arrays.stream(tagIds).map((id) -> "\"" + id + "\"").toList()) + "]";
	}

	private String body(String fields) {
		return "{\"accountId\":\"%s\",\"side\":\"BUY\",\"lot\":\"0.10\",\"entryPrice\":\"2650\",\"openedAt\":\"2026-01-05T08:00:00Z\",%s}"
			.formatted(this.account, fields);
	}

}
