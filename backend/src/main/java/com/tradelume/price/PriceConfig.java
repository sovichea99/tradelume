package com.tradelume.price;

import java.time.Clock;
import java.util.random.RandomGenerator;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PriceConfig {

	@Bean
	PriceProvider priceProvider(PriceProperties properties, Clock clock) {
		return switch (properties.provider()) {
			case "fake" -> new FakePriceProvider(properties.fake(), clock, RandomGenerator.getDefault());
			case "tiingo" -> TiingoPriceProvider.create(properties.tiingo(), clock);
			default -> throw new IllegalStateException(
					"PRICE_PROVIDER is '%s', but the choices are: fake, tiingo".formatted(properties.provider()));
		};
	}

}
