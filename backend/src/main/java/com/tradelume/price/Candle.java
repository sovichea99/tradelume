package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Instant;

import com.tradelume.common.Decimals;

/** The bid prices of one period. The time is its start. */
public record Candle(Instant time, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close) {

	public Candle {
		open = Decimals.trim(open);
		high = Decimals.trim(high);
		low = Decimals.trim(low);
		close = Decimals.trim(close);
		if (high.compareTo(open.max(close)) < 0 || low.compareTo(open.min(close)) > 0) {
			throw new IllegalArgumentException("Invalid candle at " + time);
		}
	}

	static Candle first(Instant time, BigDecimal price) {
		return new Candle(time, price, price, price, price);
	}

	Candle with(BigDecimal price) {
		return new Candle(this.time, this.open, this.high.max(price), this.low.min(price), price);
	}

	/** This candle continued by a later part of the same period. */
	Candle continuedBy(Candle later) {
		return new Candle(this.time, this.open, this.high.max(later.high), this.low.min(later.low), later.close);
	}

}
