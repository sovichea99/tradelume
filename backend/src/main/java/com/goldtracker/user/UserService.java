package com.goldtracker.user;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import com.goldtracker.common.error.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private static final String UNIQUE_EMAIL_INDEX = "ux_users_email";

	private final UserRepository users;

	private final Clock clock;

	UserService(UserRepository users, Clock clock) {
		this.users = users;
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

	@Transactional(readOnly = true)
	public Optional<User> findById(UUID id) {
		return this.users.findById(id);
	}

}
