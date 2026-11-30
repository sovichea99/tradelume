package com.tradelume.price;

/** Called by one thread at a time. An exception from a listener does not stop the ticks. */
public interface PriceListener {

	void onTick(Tick tick);

	/** The connection was lost. Called at most once, and not after {@link PriceConnection#close()}. */
	void onLost(Throwable cause);

}
