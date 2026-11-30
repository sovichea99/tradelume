package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class TickTests {

	@ParameterizedTest
	@CsvSource({ "0, 1", "-1, 1", "2.01, 2.00" })
	void refusesImpossiblePrices(BigDecimal bid, BigDecimal ask) {
		assertThatIllegalArgumentException().isThrownBy(() -> new Tick("XAUUSD", bid, ask, Instant.EPOCH));
	}

	@Test
	void allowsNoSpread() {
		assertThatNoException().isThrownBy(() -> new Tick("XAUUSD", BigDecimal.ONE, BigDecimal.ONE, Instant.EPOCH));
	}

	@Test
	void needsEverything() {
		assertThatNullPointerException().isThrownBy(() -> new Tick(null, BigDecimal.ONE, BigDecimal.ONE, Instant.EPOCH));
		assertThatNullPointerException().isThrownBy(() -> new Tick("XAUUSD", null, BigDecimal.ONE, Instant.EPOCH));
		assertThatNullPointerException().isThrownBy(() -> new Tick("XAUUSD", BigDecimal.ONE, null, Instant.EPOCH));
		assertThatNullPointerException().isThrownBy(() -> new Tick("XAUUSD", BigDecimal.ONE, BigDecimal.ONE, null));
	}

}
