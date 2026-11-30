package com.tradelume.price;

import java.nio.charset.StandardCharsets;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

@Configuration(proxyBeanMethods = false)
@EnableWebSocketMessageBroker
class PriceSocketConfig implements WebSocketMessageBrokerConfigurer {

	private static final int HEARTBEAT_MILLIS = 10_000;

	private static final int MAX_FRAME_BYTES = 8 * 1024;

	/** More than a minute of prices. A client that is further behind is disconnected. */
	private static final int SEND_BUFFER_BYTES = 64 * 1024;

	private static final int SEND_TIME_MILLIS = 5_000;

	private final String origin;

	private final PriceProperties.Socket properties;

	private final JwtDecoder decoder;

	private final Clock clock;

	private final ThreadPoolTaskScheduler scheduler = scheduler();

	private final PriceSocketSessions sessions;

	PriceSocketConfig(@Value("${app.origin}") String origin, PriceProperties properties, JwtDecoder decoder,
			Clock clock) {
		this.origin = origin;
		this.properties = properties.socket();
		this.decoder = decoder;
		this.clock = clock;
		this.sessions = new PriceSocketSessions(this.scheduler, this.properties.connectionsPerUser());
	}

	@Bean
	PriceSocketSessions priceSocketSessions() {
		return this.sessions;
	}

	/** A bean only so that Spring stops it. */
	@Bean
	ThreadPoolTaskScheduler priceSocketScheduler() {
		return this.scheduler;
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		registry.addEndpoint("/ws").setAllowedOrigins(this.origin);
		registry.setErrorHandler(new ErrorHandler());
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/topic")
			.setHeartbeatValue(new long[] { HEARTBEAT_MILLIS, HEARTBEAT_MILLIS })
			.setTaskScheduler(this.scheduler);
		// An older price must never arrive after a newer one.
		registry.setPreservePublishOrder(true);
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(new PriceSocketGuard(this.decoder, this.sessions));
	}

	@Override
	public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
		registration.setMessageSizeLimit(MAX_FRAME_BYTES)
			.setSendBufferSizeLimit(SEND_BUFFER_BYTES)
			.setSendTimeLimit(SEND_TIME_MILLIS)
			.addDecoratorFactory(this::trackSessions);
	}

	private WebSocketHandler trackSessions(WebSocketHandler handler) {
		return new WebSocketHandlerDecorator(handler) {
			@Override
			public void afterConnectionEstablished(WebSocketSession session) throws Exception {
				PriceSocketConfig.this.sessions.opened(session, PriceSocketConfig.this.clock.instant()
					.plus(PriceSocketConfig.this.properties.authenticateWithin()));
				super.afterConnectionEstablished(session);
			}

			@Override
			public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
				PriceSocketConfig.this.sessions.closed(session.getId());
				super.afterConnectionClosed(session, status);
			}
		};
	}

	private static ThreadPoolTaskScheduler scheduler() {
		ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
		scheduler.setThreadNamePrefix("price-socket-");
		scheduler.setDaemon(true);
		scheduler.setRemoveOnCancelPolicy(true);
		scheduler.initialize();
		return scheduler;
	}

	/** Tells the client why a frame was refused, and nothing else. */
	private static final class ErrorHandler extends StompSubProtocolErrorHandler {

		@Override
		public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> clientMessage, Throwable ex) {
			String reason = "FORBIDDEN";
			for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
				if (cause instanceof PriceSocketException) {
					reason = cause.getMessage();
				}
			}
			StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.ERROR);
			frame.setMessage(reason);
			frame.setLeaveMutable(true);
			return MessageBuilder.createMessage("".getBytes(StandardCharsets.UTF_8), frame.getMessageHeaders());
		}

	}

}
