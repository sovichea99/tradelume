package com.tradelume.price;

/** A source of live prices. Reconnecting and checking for stale prices is not its job. */
public interface PriceProvider {

	/**
	 * Opens a connection that delivers ticks until it is closed or lost.
	 * @throws PriceProviderException if the connection cannot be opened
	 */
	PriceConnection connect(PriceListener listener);

}
