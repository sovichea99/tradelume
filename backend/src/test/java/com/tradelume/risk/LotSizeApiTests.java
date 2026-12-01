package com.tradelume.risk;

import java.util.List;
import java.util.UUID;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LotSizeApiTests extends ApiTest {

	private UUID user;

	@BeforeEach
	void createUser() {
		this.user = newUser();
	}

	@Test
	void calculates() {
		var result = lotSize("\"10000\"", "\"1\"", "\"2650.00\"", "\"2645.00\"").expect(200);
		assertThat(result.<String>json("$.lot")).isEqualTo("0.20");
		assertThat(result.<String>json("$.riskAmount")).isEqualTo("100.00");
		assertThat(result.<String>json("$.actualRisk")).isEqualTo("100.00");
		assertThat(result.<List<String>>json("$.warnings")).isEmpty();
	}

	@Test
	void warnsInTheOrderOfTheContract() {
		var result = lotSize("\"1000000000\"", "\"100\"", "\"2650.00\"", "\"2649.99\"").expect(200);
		assertThat(result.<String>json("$.lot")).isEqualTo("1000.00");
		assertThat(result.<String>json("$.riskAmount")).isEqualTo("1000000000.00");
		assertThat(result.<String>json("$.actualRisk")).isEqualTo("1000.00");
		assertThat(result.<List<String>>json("$.warnings")).containsExactly("ABOVE_MAX_LOT", "HIGH_RISK");
	}

	@Test
	void belowTheSmallestLot() {
		var result = lotSize("\"100\"", "\"1\"", "\"2650.00\"", "\"2645.00\"").expect(200);
		assertThat(result.<String>json("$.lot")).isEqualTo("0.00");
		assertThat(result.<String>json("$.actualRisk")).isEqualTo("0.00");
		assertThat(result.<List<String>>json("$.warnings")).containsExactly("BELOW_MIN_LOT");
	}

	@ParameterizedTest(name = "{0} = {1}")
	@CsvSource(delimiter = '|', value = {
			"accountBalance | null", "accountBalance | \"0\"", "accountBalance | \"-1\"",
			"accountBalance | \"1000000000.00001\"", "accountBalance | \"100.000001\"",
			"riskPercent | null", "riskPercent | \"0\"", "riskPercent | \"-1\"", "riskPercent | \"100.01\"",
			"riskPercent | \"1.001\"", "entryPrice | null", "entryPrice | \"0\"", "entryPrice | \"-1\"",
			"entryPrice | \"1000000.00001\"", "entryPrice | \"2650.000001\"", "stopLoss | null", "stopLoss | \"0\"",
			"stopLoss | \"-1\"", "stopLoss | \"1000001\"", "stopLoss | \"2645.000001\"" })
	void rejectsAnInvalidField(String field, String value) {
		String balance = field.equals("accountBalance") ? value : "\"10000\"";
		String percent = field.equals("riskPercent") ? value : "\"1\"";
		String entry = field.equals("entryPrice") ? value : "\"2650.00\"";
		String stop = field.equals("stopLoss") ? value : "\"2645.00\"";
		lotSize(balance, percent, entry, stop).expectInvalid(field);
	}

	@Test
	void rejectsAStopAtTheEntry() {
		lotSize("\"10000\"", "\"1\"", "\"2650.00\"", "\"2650\"").expectInvalid("stopLoss");
	}

	@Test
	void listsEveryInvalidField() {
		var result = post(this.user, "/risk/lot-size", "{}");
		result.expectProblem(400, "VALIDATION_ERROR");
		assertThat(result.<List<String>>json("$.errors[*].field")).containsExactlyInAnyOrder("accountBalance",
				"riskPercent", "entryPrice", "stopLoss");
	}

	@Test
	void acceptsTheLimits() {
		lotSize("\"1000000000\"", "\"100\"", "\"1000000\"", "\"0.00001\"").expect(200);
	}

	@Test
	void theSmallestValuesRiskNothing() {
		var result = lotSize("\"0.00001\"", "\"0.01\"", "\"0.00002\"", "\"0.00001\"").expect(200);
		assertThat(result.<String>json("$.lot")).isEqualTo("0.00");
		assertThat(result.<String>json("$.riskAmount")).isEqualTo("0.00");
		assertThat(result.<String>json("$.actualRisk")).isEqualTo("0.00");
		assertThat(result.<List<String>>json("$.warnings")).containsExactly("BELOW_MIN_LOT");
	}

	@Test
	void anExponentDoesNotReachTheResult() {
		var result = lotSize("\"1E+9\"", "\"1\"", "\"2650.00\"", "\"2645.00\"").expect(200);
		assertThat(result.<String>json("$.lot")).isEqualTo("1000.00");
		assertThat(result.<String>json("$.riskAmount")).isEqualTo("10000000.00");
		assertThat(result.<String>json("$.actualRisk")).isEqualTo("500000.00");
		assertThat(result.<List<String>>json("$.warnings")).containsExactly("ABOVE_MAX_LOT");
	}

	@Test
	void rejectsAnUnreadableBody() {
		post(this.user, "/risk/lot-size", "{").expectProblem(400, "MALFORMED_REQUEST");
	}

	@Test
	void needsAToken() {
		post(null, "/risk/lot-size", body("\"10000\"", "\"1\"", "\"2650.00\"", "\"2645.00\""))
			.expectProblem(401, "UNAUTHORIZED");
	}

	private Response lotSize(String balance, String riskPercent, String entry, String stop) {
		return post(this.user, "/risk/lot-size", body(balance, riskPercent, entry, stop));
	}

	private static String body(String balance, String riskPercent, String entry, String stop) {
		return """
				{ "accountBalance": %s, "riskPercent": %s, "entryPrice": %s, "stopLoss": %s }
				""".formatted(balance, riskPercent, entry, stop);
	}

}
