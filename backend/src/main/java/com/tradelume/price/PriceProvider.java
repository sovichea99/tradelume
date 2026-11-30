package com.tradelume.price;

import java.util.List;

/** A source of live prices and their history. Reconnecting, checking for stale prices and caching is not its job. */
interface PriceProvider {

	/**
	 * Opens a connection that delivers ticks until it is closed or lost.
	 * @throws PriceProviderException if the connection cannot be opened
	 */
	PriceConnection connect(PriceListener listener);

	/** Whether the prices are made up. Users must be told. */
	boolean isSimulated();

	/**
	 * Loads the newest candles, oldest first. Periods without prices are left out, and the last candle may
	 * still be open.
	 * @throws PriceProviderException if they cannot be loaded
	 */
	List<Candle> candles(Timeframe timeframe, int count);

}
