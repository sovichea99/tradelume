package com.tradelume.price;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.tradelume.common.error.ApiException;
import com.tradelume.common.error.ErrorCode;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Candles of every timeframe: the history of the provider, continued by the live ticks. */
@Service
class CandleService {

	private final Map<Timeframe, CandleSeries> series = new EnumMap<>(Timeframe.class);

	CandleService(PriceProvider provider, Clock clock) {
		for (Timeframe timeframe : Timeframe.values()) {
			this.series.put(timeframe, new CandleSeries(timeframe, provider, clock));
		}
	}

	/** Called for every tick, in order. */
	void add(Tick tick) {
		this.series.values().forEach((series) -> series.add(tick));
	}

	/** Called when ticks arrive again after a time in which some may have been missed. */
	void connected() {
		this.series.values().forEach(CandleSeries::outdated);
	}

	@Nullable Candle currentMinute() {
		return this.series.get(Timeframe.M1).last();
	}

	List<Candle> latest(Timeframe timeframe, int limit) {
		List<Candle> candles = this.series.get(timeframe).latest(limit);
		if (candles == null) {
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.INTERNAL_ERROR,
					"The price history is not available right now.");
		}
		return candles;
	}

}
