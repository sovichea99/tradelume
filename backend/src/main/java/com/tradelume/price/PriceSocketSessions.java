package com.tradelume.price;

import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;

import com.tradelume.price.PriceSocketException.Reason;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

/** The open connections: who they belong to, and until when they may stay open. */
class PriceSocketSessions {

	/** Codes from 4000 are free for applications to use. */
	static final CloseStatus TOKEN_EXPIRED = new CloseStatus(4401, "token expired");

	private static final Logger log = LoggerFactory.getLogger(PriceSocketSessions.class);

	private final TaskScheduler scheduler;

	private final int connectionsPerUser;

	private final Map<String, Entry> entries = new HashMap<>();

	private final Map<String, Set<String>> byUser = new HashMap<>();

	PriceSocketSessions(TaskScheduler scheduler, int connectionsPerUser) {
		this.scheduler = scheduler;
		this.connectionsPerUser = connectionsPerUser;
	}

	synchronized void opened(WebSocketSession session, Instant authenticateUntil) {
		Entry entry = new Entry(session);
		this.entries.put(session.getId(), entry);
		entry.closing = closeAt(session, authenticateUntil, CloseStatus.POLICY_VIOLATION);
	}

	/** Throws if the connection is already authenticated, or the user has too many. */
	synchronized void authenticated(String sessionId, String user, Instant expiresAt) {
		Entry entry = this.entries.get(sessionId);
		if (entry == null || entry.user != null) {
			throw new PriceSocketException(Reason.FORBIDDEN);
		}
		Set<String> sessions = this.byUser.computeIfAbsent(user, (key) -> new HashSet<>());
		if (sessions.size() >= this.connectionsPerUser) {
			throw new PriceSocketException(Reason.TOO_MANY_CONNECTIONS);
		}
		sessions.add(sessionId);
		entry.user = user;
		entry.cancelClosing();
		entry.closing = closeAt(entry.session, expiresAt, TOKEN_EXPIRED);
	}

	/** Throws if the connection is not authenticated, or already has a subscription. */
	synchronized void subscribed(String sessionId, @Nullable String subscription) {
		Entry entry = this.entries.get(sessionId);
		if (entry == null || entry.user == null) {
			throw new PriceSocketException(Reason.UNAUTHORIZED);
		}
		if (subscription == null || entry.subscription != null) {
			throw new PriceSocketException(Reason.FORBIDDEN);
		}
		entry.subscription = subscription;
	}

	synchronized void unsubscribed(String sessionId, @Nullable String subscription) {
		Entry entry = this.entries.get(sessionId);
		if (entry != null && entry.subscription != null && entry.subscription.equals(subscription)) {
			entry.subscription = null;
		}
	}

	synchronized void closed(String sessionId) {
		Entry entry = this.entries.remove(sessionId);
		if (entry == null) {
			return;
		}
		entry.cancelClosing();
		if (entry.user != null) {
			this.byUser.computeIfPresent(entry.user, (user, sessions) -> {
				sessions.remove(sessionId);
				return sessions.isEmpty() ? null : sessions;
			});
		}
	}

	synchronized int count() {
		return this.entries.size();
	}

	private ScheduledFuture<?> closeAt(WebSocketSession session, Instant time, CloseStatus status) {
		return this.scheduler.schedule(() -> {
			try {
				session.close(status);
			}
			catch (IOException ex) {
				log.debug("Could not close a WebSocket session", ex);
			}
		}, time);
	}

	private static final class Entry {

		private final WebSocketSession session;

		private ScheduledFuture<?> closing;

		private @Nullable String user;

		private @Nullable String subscription;

		private Entry(WebSocketSession session) {
			this.session = session;
		}

		private void cancelClosing() {
			this.closing.cancel(false);
		}

	}

}
