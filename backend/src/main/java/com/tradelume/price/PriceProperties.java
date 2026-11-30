package com.tradelume.price;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.price")
record PriceProperties(String provider, Fake fake) {

	record Fake(Duration interval, Duration pauseEvery, Duration pauseFor) {
	}

}
