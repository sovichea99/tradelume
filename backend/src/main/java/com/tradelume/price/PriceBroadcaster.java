package com.tradelume.price;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/** Sends every price update to all connected clients. */
@Component
class PriceBroadcaster {

	static final String TOPIC = "/topic/xauusd";

	private final SimpMessagingTemplate messaging;

	PriceBroadcaster(SimpMessagingTemplate messaging) {
		this.messaging = messaging;
	}

	@EventListener
	void onUpdate(PriceUpdate update) {
		this.messaging.convertAndSend(TOPIC, update);
	}

}
