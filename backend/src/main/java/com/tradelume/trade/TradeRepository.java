package com.tradelume.trade;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** The specification must come from {@link TradeSpecifications}, which always filters by user. */
interface TradeRepository extends Repository<Trade, UUID>, JpaSpecificationExecutor<Trade> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from Trade t where t.id = :id and t.userId = :userId and t.deletedAt is null")
	Optional<Trade> findAndLock(UUID id, UUID userId);

	@Modifying(clearAutomatically = true)
	@Query(nativeQuery = true, value = "UPDATE trades SET screenshot_key = :key WHERE id = :id AND user_id = :userId")
	void setScreenshotKey(UUID id, UUID userId, @Nullable String key);

	/** Includes deleted trades. */
	long countByUserIdAndAccountIdInAndCreatedAtGreaterThanEqual(UUID userId, Collection<UUID> accountIds, Instant from);

	Trade saveAndFlush(Trade trade);

	Optional<Trade> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

}
