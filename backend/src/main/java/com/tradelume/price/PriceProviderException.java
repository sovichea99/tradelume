package com.tradelume.price;

/** The provider cannot be reached, or refused the connection. */
public class PriceProviderException extends RuntimeException {

	public PriceProviderException(String message) {
		super(message);
	}

	public PriceProviderException(String message, Throwable cause) {
		super(message, cause);
	}

}
