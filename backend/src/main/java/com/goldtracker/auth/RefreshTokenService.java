package com.goldtracker.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single-use refresh tokens. Every login starts a family; each refresh replaces the token within it.
 * Using a token that was already replaced means it may be stolen, so the whole family is revoked.
 */
@Service
class RefreshTokenService {

	private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

	private static final int TOKEN_BYTES = 32;

	private final RefreshTokenRepository tokens;

	private final JdbcClient jdbc;

	private final AuthProperties properties;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	RefreshTokenService(RefreshTokenRepository tokens, JdbcClient jdbc, AuthProperties properties, Clock clock) {
		this.tokens = tokens;
		this.jdbc = jdbc;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional
	String startFamily(UUID userId) {
		return issue(userId, UUID.randomUUID(), this.clock.instant());
	}

	/**
	 * Returns empty for an unusable token. It must not throw, because that would roll back the
	 * revocation of the family.
	 */
	@Transactional
	Optional<Rotation> rotate(String value) {
		return lock(value).flatMap((token) -> {
			Instant now = this.clock.instant();
			if (token.isRevoked()) {
				log.warn("Revoked refresh token used, revoking family {} of user {}", token.getFamilyId(),
						token.getUserId());
				this.tokens.revokeFamily(token.getFamilyId(), now);
				return Optional.empty();
			}
			if (token.isExpired(now)) {
				return Optional.empty();
			}
			token.revoke(now);
			return Optional
				.of(new Rotation(token.getUserId(), issue(token.getUserId(), token.getFamilyId(), now)));
		});
	}

	@Transactional
	void revoke(String value) {
		lock(value).ifPresent((token) -> this.tokens.revokeFamily(token.getFamilyId(), this.clock.instant()));
	}

	/**
	 * Locks the family until the end of the transaction, then loads the token. Locking only the token
	 * row is not enough: a revocation could miss a token inserted by a concurrent rotation.
	 */
	private Optional<RefreshToken> lock(String value) {
		String hash = hash(value);
		return this.tokens.findFamilyId(hash).map((familyId) -> {
			this.jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")
				.param(familyId.toString())
				.query((rs) -> {
				});
			return this.tokens.getByTokenHash(hash);
		});
	}

	private String issue(UUID userId, UUID familyId, Instant now) {
		byte[] bytes = new byte[TOKEN_BYTES];
		this.random.nextBytes(bytes);
		String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		this.tokens
			.save(new RefreshToken(userId, familyId, hash(value), now.plus(this.properties.refreshTtl()), now));
		return value;
	}

	static String hash(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	record Rotation(UUID userId, String token) {
	}

}
