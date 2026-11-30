package com.tradelume.price;

import java.time.Instant;

import com.tradelume.price.PriceSocketException.Reason;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** Checks every frame a client sends. Whatever is not explicitly allowed is refused. */
class PriceSocketGuard implements ChannelInterceptor {

	private static final String BEARER = "Bearer ";

	private final JwtDecoder decoder;

	private final PriceSocketSessions sessions;

	PriceSocketGuard(JwtDecoder decoder, PriceSocketSessions sessions) {
		this.decoder = decoder;
		this.sessions = sessions;
	}

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
		if (frame == null) {
			throw new PriceSocketException(Reason.FORBIDDEN);
		}
		SimpMessageType type = frame.getMessageType();
		switch (type) {
			case CONNECT -> authenticate(frame);
			case SUBSCRIBE -> {
				if (!PriceBroadcaster.TOPIC.equals(frame.getDestination())) {
					throw new PriceSocketException(Reason.FORBIDDEN);
				}
				this.sessions.subscribed(frame.getSessionId(), frame.getSubscriptionId());
			}
			case UNSUBSCRIBE -> this.sessions.unsubscribed(frame.getSessionId(), frame.getSubscriptionId());
			case HEARTBEAT, DISCONNECT -> {
			}
			case null, default -> throw new PriceSocketException(Reason.FORBIDDEN);
		}
		return message;
	}

	private void authenticate(StompHeaderAccessor frame) {
		String header = frame.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER)) {
			throw new PriceSocketException(Reason.UNAUTHORIZED);
		}
		Jwt token;
		try {
			token = this.decoder.decode(header.substring(BEARER.length()));
		}
		catch (JwtException ex) {
			throw new PriceSocketException(Reason.UNAUTHORIZED);
		}
		Instant expiresAt = token.getExpiresAt();
		if (token.getSubject() == null || expiresAt == null) {
			throw new PriceSocketException(Reason.UNAUTHORIZED);
		}
		this.sessions.authenticated(frame.getSessionId(), token.getSubject(), expiresAt);
	}

}
