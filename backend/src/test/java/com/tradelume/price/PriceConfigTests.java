package com.tradelume.price;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class PriceConfigTests {

	@Test
	void choosesTheFakeProvider() {
		assertThat(create("fake")).isInstanceOf(FakePriceProvider.class);
	}

	@ParameterizedTest
	@ValueSource(strings = { "unknown", "", "FAKE" })
	void refusesUnknownNames(String name) {
		assertThatIllegalStateException().isThrownBy(() -> create(name))
			.withMessageContaining("PRICE_PROVIDER is '" + name + "'")
			.withMessageContaining("fake");
	}

	@Test
	void tiingoNeedsAKey() {
		assertThatIllegalStateException().isThrownBy(() -> create("tiingo")).withMessageContaining("PRICE_API_KEY");
	}

	private static PriceProvider create(String name) {
		return new PriceConfig().priceProvider(new PriceProperties(name, null, null,
				new PriceProperties.Tiingo("", URI.create("ws://localhost"), URI.create("http://localhost"), 40, 900),
				new PriceProperties.Fake(Duration.ofSeconds(1), Duration.ZERO, Duration.ZERO)), Clock.systemUTC());
	}

}
