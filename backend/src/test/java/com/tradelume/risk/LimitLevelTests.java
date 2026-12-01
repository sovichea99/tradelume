package com.tradelume.risk;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LimitLevelTests {

	@ParameterizedTest
	@CsvSource({ "0, 250, OK", "199.99999, 250, OK", "200, 250, NEAR", "249.99999, 250, NEAR", "250, 250, REACHED",
			"250.00, 250.00000, REACHED", "900, 250, REACHED", "0, 0.01, OK", "0.01, 0.01, REACHED",
			// Trades: with a limit of 1 there is nothing in between
			"0, 1, OK", "1, 1, REACHED", "3, 4, OK", "4, 5, NEAR", "5, 5, REACHED", "799, 1000, OK", "800, 1000, NEAR" })
	void compares(BigDecimal used, BigDecimal limit, LimitLevel expected) {
		assertThat(LimitLevel.of(used, limit)).isEqualTo(expected);
	}

	@Test
	void noLimitIsNeverReached() {
		assertThat(LimitLevel.of(new BigDecimal("1000000"), null)).isEqualTo(LimitLevel.OK);
	}

}
