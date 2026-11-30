package com.tradelume.price;

import org.springframework.messaging.MessagingException;

/** A frame that is refused. The reason is sent to the client. */
class PriceSocketException extends MessagingException {

	PriceSocketException(Reason reason) {
		super(reason.name());
	}

	enum Reason {

		UNAUTHORIZED, FORBIDDEN, TOO_MANY_CONNECTIONS

	}

}
