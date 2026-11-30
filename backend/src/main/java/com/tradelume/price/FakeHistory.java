package com.tradelume.price;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

/**
 * The past of the fake market. Before the start it is a fixed curve that ends at the first live price;
 * after it, it is what the market really did. Every timeframe is put together from the same minutes, so
 * they always agree. Counts in whole cents.
 */
class FakeHistory {

	private static final int MINUTE = 60;

	private static final int MAX_RECORDED = 10_000;

	/** Waves of noise: how long one is in seconds, and how far it moves the price in cents. */
	private static final int[][] WAVES = { { 5 * 24 * 3600, 2500 }, { 24 * 3600, 1500 }, { 6 * 3600, 600 },
			{ 3600, 250 }, { 600, 90 }, { 120, 30 } };

	private static final int MAX_WICK = 18;

	private final long started;

	private final long offset;

	private final TreeMap<Long, long[]> recorded = new TreeMap<>();

	FakeHistory(Instant started, long startPrice) {
		this.started = started.getEpochSecond();
		this.offset = startPrice - curve(this.started);
	}

	void record(Instant time, long bid) {
		long minute = Math.floorDiv(time.getEpochSecond(), MINUTE) * MINUTE;
		this.recorded.merge(minute, new long[] { bid, bid, bid, bid }, FakeHistory::join);
		if (this.recorded.size() > MAX_RECORDED) {
			this.recorded.pollFirstEntry();
		}
	}

	List<Candle> candles(Timeframe timeframe, int count, Instant now) {
		List<Candle> candles = new ArrayList<>();
		long length = timeframe.length().toSeconds();
		long bucket = timeframe.start(now).getEpochSecond();
		// Far more than any weekend, so that the loop always ends.
		long oldest = bucket - length * (count * 2L + 100) - Duration.ofDays(10).toSeconds();
		for (; candles.size() < count && bucket > oldest; bucket -= length) {
			long[] candle = null;
			for (long hour = bucket; hour < bucket + length; hour += 3600) {
				long end = Math.min(hour + 3600, bucket + length);
				boolean open = isOpen(hour);
				for (long minute = hour; minute < end; minute += MINUTE) {
					long[] part = join(open ? curveMinute(minute) : null, this.recorded.get(minute));
					candle = join(candle, part);
				}
			}
			if (candle != null) {
				candles.add(new Candle(Instant.ofEpochSecond(bucket), cents(candle[0]), cents(candle[1]),
						cents(candle[2]), cents(candle[3])));
			}
		}
		Collections.reverse(candles);
		return candles;
	}

	/** Sessions only start and end on the hour. */
	private static boolean isOpen(long second) {
		return MarketHours.openSince(Instant.ofEpochSecond(second)).isPresent();
	}

	private long @Nullable [] curveMinute(long minute) {
		if (minute >= this.started) {
			return null;
		}
		long open = curve(minute) + this.offset;
		long close = curve(Math.min(minute + MINUTE, this.started)) + this.offset;
		long wick = Math.floorMod(mix(minute), 2 * MAX_WICK);
		return new long[] { open, Math.max(open, close) + Math.min(wick, MAX_WICK),
				Math.min(open, close) - Math.max(0, wick - MAX_WICK), close };
	}

	private static long curve(long second) {
		double price = 0;
		for (int[] wave : WAVES) {
			long index = Math.floorDiv(second, wave[0]);
			double part = Math.floorMod(second, wave[0]) / (double) wave[0];
			double smooth = part * part * (3 - 2 * part);
			price += wave[1] * (noise(wave[0], index) * (1 - smooth) + noise(wave[0], index + 1) * smooth);
		}
		return Math.round(price);
	}

	/** From -1 to 1, always the same for the same point. */
	private static double noise(long wave, long index) {
		return Math.floorMod(mix(wave * 1_000_003L + index), 2001) / 1000.0 - 1;
	}

	/** Spreads neighbouring numbers far apart (SplitMix64). */
	private static long mix(long value) {
		long z = value + 0x9E3779B97F4A7C15L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** Two parts of one period, the earlier one first: open, high, low, close. */
	private static long @Nullable [] join(long @Nullable [] earlier, long @Nullable [] later) {
		if (earlier == null || later == null) {
			return (earlier == null) ? later : earlier;
		}
		return new long[] { earlier[0], Math.max(earlier[1], later[1]), Math.min(earlier[2], later[2]), later[3] };
	}

	private static BigDecimal cents(long value) {
		return BigDecimal.valueOf(value, 2);
	}

}
