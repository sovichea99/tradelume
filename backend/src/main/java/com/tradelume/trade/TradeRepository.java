package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.tradelume.summary.AccountDay;
import com.tradelume.summary.DayTotals;
import jakarta.persistence.LockModeType;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** The specification must come from {@link TradeSpecifications}, which always filters by user. */
interface TradeRepository extends Repository<Trade, UUID>, JpaSpecificationExecutor<Trade> {

	@Query("select t.accountId from Trade t where t.id = :id and t.userId = :userId and t.deletedAt is null")
	Optional<UUID> findAccountId(UUID id, UUID userId);

	/** Only closed trades have a trading date. The sum is null without any. */
	@Query("""
			select new com.tradelume.summary.DayTotals(sum(t.pnl), count(t),
				count(case when t.pnl > 0 then 1 end), count(case when t.pnl < 0 then 1 end))
			from Trade t
			where t.userId = :userId and t.accountId = :accountId and t.tradingDate = :date and t.deletedAt is null""")
	DayTotals totals(UUID userId, UUID accountId, LocalDate date);

	@Query("""
			select new com.tradelume.summary.AccountDay(t.accountId, t.tradingDate, sum(t.pnl), count(t),
				count(case when t.pnl > 0 then 1 end), count(case when t.pnl < 0 then 1 end))
			from Trade t
			where t.userId = :userId and t.tradingDate is not null and t.deletedAt is null
			group by t.accountId, t.tradingDate""")
	List<AccountDay> totals(UUID userId);

	@Query("""
			select new com.tradelume.trade.ClosedTrade(t.closedAt, t.tradingDate, t.pnl) from Trade t
			where t.userId = :userId and t.accountId = :accountId and t.deletedAt is null
				and t.tradingDate between :from and :to
			order by t.closedAt, t.id""")
	List<ClosedTrade> closed(UUID userId, UUID accountId, LocalDate from, LocalDate to);

	@Query("""
			select new com.tradelume.trade.OpenedTrade(t.id, t.openedAt, t.pnl) from Trade t
			where t.userId = :userId and t.accountId = :accountId and t.deletedAt is null
				and t.tradingDate between :from and :to""")
	List<OpenedTrade> closedByOpening(UUID userId, UUID accountId, LocalDate from, LocalDate to);

	@Query("""
			select coalesce(sum(t.pnl), 0) from Trade t
			where t.userId = :userId and t.accountId = :accountId and t.deletedAt is null and t.tradingDate < :date""")
	BigDecimal pnlBefore(UUID userId, UUID accountId, LocalDate date);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from Trade t where t.id = :id and t.userId = :userId and t.deletedAt is null")
	Optional<Trade> findAndLock(UUID id, UUID userId);

	@Modifying(clearAutomatically = true)
	@Query(nativeQuery = true, value = "UPDATE trades SET screenshot_key = :key WHERE id = :id AND user_id = :userId")
	void setScreenshotKey(UUID id, UUID userId, @Nullable String key);

	@Query("""
			select count(t) from Trade t
			where t.userId = :userId and t.accountId in :accountIds and t.deletedAt is null
				and t.openedAt >= :from and t.openedAt < :to""")
	long countOpened(UUID userId, Collection<UUID> accountIds, Instant from, Instant to);

	/** Includes deleted trades. */
	long countByUserIdAndAccountIdInAndCreatedAtGreaterThanEqual(UUID userId, Collection<UUID> accountIds, Instant from);

	Trade saveAndFlush(Trade trade);

	Optional<Trade> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

}
