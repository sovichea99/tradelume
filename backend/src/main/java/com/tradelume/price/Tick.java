package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** The price at a moment. Buyers pay the ask, sellers get the bid. */
public record Tick(String symbol, BigDecimal bid, BigDecimal ask, Instant time) {

	public Tick {
		Objects.requireNonNull(symbol, "symbol");
		Objects.requireNonNull(time, "time");
		if (bid.signum() <= 0 || ask.compareTo(bid) < 0) {
			throw new IllegalArgumentException("Invalid price: bid %s, ask %s".formatted(bid, ask));
		}
	}

}
