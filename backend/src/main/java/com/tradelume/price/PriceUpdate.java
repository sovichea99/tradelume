package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Instant;

import com.tradelume.common.Decimals;
import org.jspecify.annotations.Nullable;

/** What clients see, also published as an application event. Price and time are null until the first tick. */
public record PriceUpdate(String symbol, @Nullable BigDecimal bid, @Nullable BigDecimal ask, @Nullable Instant time,
		PriceStatus status, boolean simulated, @Nullable Candle candle) {

	static final String SYMBOL = "XAUUSD";

	static PriceUpdate of(@Nullable Tick tick, PriceStatus status, boolean simulated,
			@Nullable Candle candle) {
		return (tick == null) ? new PriceUpdate(SYMBOL, null, null, null, status, simulated, candle)
				: new PriceUpdate(tick.symbol(), Decimals.trim(tick.bid()), Decimals.trim(tick.ask()), tick.time(),
						status, simulated, candle);
	}

}
