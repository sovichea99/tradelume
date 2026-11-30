package com.tradelume.user;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import com.tradelume.common.error.ApiException;
import com.tradelume.common.error.ErrorCode;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private static final String UNIQUE_EMAIL_INDEX = "ux_users_email";

	private final UserRepository users;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	UserService(UserRepository users, ApplicationEventPublisher events, Clock clock) {
		this.users = users;
		this.events = events;
		this.clock = clock;
	}

	@Transactional
	public User create(String email, String passwordHash, String displayName) {
		try {
			return this.users.saveAndFlush(new User(email, passwordHash, displayName, this.clock.instant()));
		}
		catch (DataIntegrityViolationException ex) {
			if (String.valueOf(ex.getMessage()).contains(UNIQUE_EMAIL_INDEX)) {
				throw ApiException.conflict("This email is already registered.");
			}
			throw ex;
		}
	}

	@Transactional(readOnly = true)
	public Optional<User> findByEmail(String email) {
		return this.users.findByEmail(email);
	}

	/** An access token can outlive its user for a few minutes, so a missing user is not authenticated. */
	@Transactional(readOnly = true)
	public User get(UUID id) {
		return this.users.findById(id).orElseThrow(UserService::unknownUser);
	}

	/**
	 * Also locks the user until the end of the transaction, so that requests of one user that count
	 * something before adding to it run one after the other.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public User getAndLock(UUID id) {
		return this.users.findAndLockById(id).orElseThrow(UserService::unknownUser);
	}

	@Transactional
	User updateSettings(UUID id, UpdateSettingsRequest request) {
		User user = getAndLock(id);
		LocalTime cutoff = LocalTime.parse(request.dayCutoff());
		boolean moved = !user.getTimezone().equals(request.timezone()) || !user.getDayCutoff().equals(cutoff);
		user.updateSettings(request.displayName(), request.timezone(), cutoff, request.dailyLossLimit(),
				request.maxTradesPerDay(), this.clock.instant());
		if (moved) {
			this.events.publishEvent(new TradingDayChanged(id, ZoneId.of(request.timezone()), cutoff));
		}
		return user;
	}

	@Transactional(readOnly = true)
	public Optional<User> findById(UUID id) {
		return this.users.findById(id);
	}

	private static ApiException unknownUser() {
		return new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Authentication is required.");
	}

}
