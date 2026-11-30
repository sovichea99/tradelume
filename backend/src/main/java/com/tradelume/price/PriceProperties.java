package com.tradelume.price;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.price")
record PriceProperties(String provider, Feed feed, Socket socket, Fake fake) {

	record Feed(Duration publishEvery, Duration staleAfter, Duration replaceAfter, Duration reconnectMin,
			Duration reconnectMax) {
	}

	record Socket(int connectionsPerUser, Duration authenticateWithin) {
	}

	record Fake(Duration interval, Duration pauseEvery, Duration pauseFor) {
	}

}
