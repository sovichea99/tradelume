package com.tradelume.user;

import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SettingsTests extends ApiTest {

	private static final Map<String, String> VALID = Map.of("displayName", "\" New Name \"", "timezone",
			"\"Asia/Phnom_Penh\"", "dayCutoff", "\"17:00\"", "dailyLossLimit", "\"250.5\"", "maxTradesPerDay", "5");

	@Test
	void newUserHasDefaults() {
		UUID user = newUser();

		var me = get(user, "/me").expect(200);

		assertThat(me.<String>json("$.id")).isEqualTo(user.toString());
		assertThat(me.<String>json("$.timezone")).isEqualTo("UTC");
		assertThat(me.<String>json("$.dayCutoff")).isEqualTo("00:00");
		assertThat(me.<String>json("$.plan")).isEqualTo("FREE");
		assertThat(me.<Object>json("$.dailyLossLimit")).isNull();
		assertThat(me.<Object>json("$.maxTradesPerDay")).isNull();
		assertThat(me.body()).doesNotContainIgnoringCase("password");
	}

	@Test
	void updatesAndReadsBackEverySetting() {
		UUID user = newUser();

		put(user, "/me", json(VALID)).expect(200);

		var me = get(user, "/me").expect(200);
		assertThat(me.<String>json("$.displayName")).isEqualTo("New Name");
		assertThat(me.<String>json("$.timezone")).isEqualTo("Asia/Phnom_Penh");
		assertThat(me.<String>json("$.dayCutoff")).isEqualTo("17:00");
		assertThat(me.<String>json("$.dailyLossLimit")).isEqualTo("250.50");
		assertThat(me.<Integer>json("$.maxTradesPerDay")).isEqualTo(5);
	}

	@ParameterizedTest
	@CsvSource({ "UTC", "Asia/Phnom_Penh", "America/New_York" })
	void storesTheCutoffAsWrittenInAnyServerTimezone(String serverTimezone) {
		TimeZone original = TimeZone.getDefault();
		TimeZone.setDefault(TimeZone.getTimeZone(serverTimezone));
		try {
			UUID user = newUser();
			assertThat(put(user, "/me", json(VALID)).expect(200).<String>json("$.dayCutoff")).isEqualTo("17:00");
			assertThat(get(user, "/me").<String>json("$.dayCutoff")).isEqualTo("17:00");
			assertThat(this.jdbc.sql("SELECT day_cutoff::text FROM users WHERE id = ?")
				.param(user)
				.query(String.class)
				.single()).isEqualTo("17:00:00");
		}
		finally {
			TimeZone.setDefault(original);
		}
	}

	@Test
	void limitsCanBeRemoved() {
		UUID user = newUser();
		put(user, "/me", json(VALID)).expect(200);

		put(user, "/me", "{\"displayName\":\"A\",\"timezone\":\"UTC\",\"dayCutoff\":\"00:00\"}").expect(200);

		var me = get(user, "/me");
		assertThat(me.<Object>json("$.dailyLossLimit")).isNull();
		assertThat(me.<Object>json("$.maxTradesPerDay")).isNull();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|',
			textBlock = """
					displayName     | " "
					displayName     | null
					displayName     | "a\\u0000b"
					timezone        | "+07:00"
					timezone        | "Mars/Olympus"
					timezone        | null
					dayCutoff       | "24:00"
					dayCutoff       | "7:00"
					dayCutoff       | "17:00:30"
					dailyLossLimit  | "0"
					dailyLossLimit  | "-1"
					dailyLossLimit  | "1.001"
					dailyLossLimit  | "1E+40"
					maxTradesPerDay | 0
					maxTradesPerDay | 1001
					""")
	void rejectsInvalidValues(String field, String value) {
		UUID user = newUser();
		Map<String, String> fields = new java.util.HashMap<>(VALID);
		fields.put(field, value);

		put(user, "/me", json(fields)).expectInvalid(field);

		assertThat(get(user, "/me").<String>json("$.displayName")).isEqualTo("Test");
	}

	@Test
	void changesOnlyTheAuthenticatedUser() {
		UUID user = newUser();
		UUID other = newUser();
		Map<String, String> fields = new java.util.HashMap<>(VALID);
		fields.put("id", "\"" + other + "\"");
		fields.put("userId", "\"" + other + "\"");

		put(user, "/me", json(fields)).expect(200);

		assertThat(get(other, "/me").<String>json("$.displayName")).isEqualTo("Test");
	}

	@Test
	void needsAnExistingUser() {
		get(null, "/me").expectProblem(401, "UNAUTHORIZED");
		get(UUID.randomUUID(), "/me").expectProblem(401, "UNAUTHORIZED");
		put(null, "/me", json(VALID)).expectProblem(401, "UNAUTHORIZED");
	}

	private static String json(Map<String, String> fields) {
		return fields.entrySet()
			.stream()
			.map((entry) -> "\"%s\":%s".formatted(entry.getKey(), entry.getValue()))
			.collect(java.util.stream.Collectors.joining(",", "{", "}"));
	}

}
