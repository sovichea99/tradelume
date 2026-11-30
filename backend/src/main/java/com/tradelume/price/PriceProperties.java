package com.tradelume.price;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.price")
record PriceProperties(String provider, Feed feed, Socket socket, Tiingo tiingo, Fake fake) {

	record Feed(Duration publishEvery, Duration staleAfter, Duration replaceAfter, Duration reconnectMin,
			Duration reconnectMax) {
	}

	record Socket(int connectionsPerUser, Duration authenticateWithin) {
	}

	record Tiingo(String apiKey, URI streamUrl, URI restUrl, int requestsPerHour, int megabytesPerMonth) {

		/** Keeps the key out of logs. */
		@Override
		public String toString() {
			return "Tiingo";
		}

	}

	record Fake(Duration interval, Duration pauseEvery, Duration pauseFor) {
	}

}
