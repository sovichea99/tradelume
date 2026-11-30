package com.tradelume.price;

/** An open connection to a price provider. */
public interface PriceConnection extends AutoCloseable {

	/** Stops the ticks. When it returns, the listener is not called any more. Closing twice is fine. */
	@Override
	void close();

}
