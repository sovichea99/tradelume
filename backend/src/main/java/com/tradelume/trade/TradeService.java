package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountService;
import com.tradelume.account.AccountType;
import com.tradelume.billing.PlanLimitService;
import com.tradelume.common.DateRange;
import com.tradelume.common.error.ApiException;
import com.tradelume.summary.SummaryService;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TradeService {

	private static final Instant EARLIEST = Instant.parse("2000-01-01T00:00:00Z");

	private static final Duration CLOCK_DIFFERENCE = Duration.ofMinutes(1);

	private final TradeRepository trades;

	private final AccountService accounts;

	private final UserService users;

	private final PlanLimitService planLimits;

	private final SummaryService summaries;

	private final TradeTags tags;

	private final TagRepository knownTags;

	private final Clock clock;

	TradeService(TradeRepository trades, AccountService accounts, UserService users,
			PlanLimitService planLimits, SummaryService summaries, TradeTags tags, TagRepository knownTags,
			Clock clock) {
		this.trades = trades;
		this.accounts = accounts;
		this.users = users;
		this.planLimits = planLimits;
		this.summaries = summaries;
		this.tags = tags;
		this.knownTags = knownTags;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	Page<Trade> list(UUID userId, TradeFilter filter, int page, int size) {
		DateRange.check(filter.from(), filter.to());
		User user = this.users.get(userId);
		if (filter.tagId() != null && this.knownTags.findByIdAndUserId(filter.tagId(), userId).isEmpty()) {
			throw ApiException.notFound("Tag not found.");
		}
		PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Order.desc("openedAt"), Sort.Order.desc("id")));
		List<UUID> accountIds = (filter.accountId() != null)
				? List.of(this.accounts.get(userId, filter.accountId()).getId())
				: this.accounts.listActive(userId).stream().map(Account::getId).toList();
		if (accountIds.isEmpty()) {
			return Page.empty(pageRequest);
		}
		return this.trades.findAll(TradeSpecifications.visible(userId, accountIds, filter,
				ZoneId.of(user.getTimezone()), user.getDayCutoff()), pageRequest);
	}

	/** Closed trades in the order they closed. The caller has checked whose account it is. */
	@Transactional(readOnly = true)
	public List<ClosedTrade> closed(UUID userId, UUID accountId, DateRange range) {
		return this.trades.closed(userId, accountId, range.fromOrFirst(), range.toOrLast());
	}

	/** Closed trades, for grouping by when they were opened. The caller has checked whose account it is. */
	@Transactional(readOnly = true)
	public List<OpenedTrade> closedByOpening(UUID userId, UUID accountId, DateRange range) {
		return this.trades.closedByOpening(userId, accountId, range.fromOrFirst(), range.toOrLast());
	}

	/** The tags of one type on closed trades, by trade. */
	@Transactional(readOnly = true)
	public Map<UUID, List<TagRef>> tagsOfClosed(UUID userId, UUID accountId, TagType type, DateRange range) {
		return this.tags.ofClosed(userId, accountId, type, range.fromOrFirst(), range.toOrLast());
	}

	/** Trades opened from one moment until before another, open or closed by now. */
	@Transactional(readOnly = true)
	public long countOpened(UUID userId, Collection<UUID> accountIds, Instant from, Instant to) {
		return accountIds.isEmpty() ? 0 : this.trades.countOpened(userId, accountIds, from, to);
	}

	/** The P/L of everything before the range. */
	@Transactional(readOnly = true)
	public BigDecimal pnlBefore(UUID userId, UUID accountId, DateRange range) {
		return (range.from() == null) ? BigDecimal.ZERO : this.trades.pnlBefore(userId, accountId, range.from());
	}

	@Transactional(readOnly = true)
	Trade get(UUID userId, UUID id) {
		return this.trades.findByIdAndUserIdAndDeletedAtIsNull(id, userId)
			.orElseThrow(TradeService::unknownTrade);
	}

	@Transactional
	Trade create(UUID userId, TradeRequest request) {
		User user = this.users.getAndLock(userId);
		Account account = this.accounts.getAndLock(userId, request.accountId());
		if (account.isArchived()) {
			throw ApiException.notFound("Account not found.");
		}
		if (account.getType() != AccountType.PERSONAL) {
			throw ApiException.invalid("accountId", "must be a personal account");
		}
		Trade trade = new Trade(userId, account.getId(), this.clock.instant());
		apply(trade, userId, request);
		this.planLimits.checkTradesThisMonth(user.getPlan(), countAddedThisMonth(user));
		Trade saved = this.trades.saveAndFlush(trade);
		this.tags.replace(userId, saved.getId(), request.tagIds());
		summarize(saved, null);
		return saved;
	}

	/** Personal trades the user added this month, including deleted ones, so that deleting frees nothing. */
	@Transactional(readOnly = true)
	public long countAddedThisMonth(User user) {
		Instant start = this.clock.instant()
			.atZone(ZoneId.of(user.getTimezone()))
			.toLocalDate()
			.withDayOfMonth(1)
			.atStartOfDay(ZoneId.of(user.getTimezone()))
			.toInstant();
		return this.trades.countByUserIdAndAccountIdInAndCreatedAtGreaterThanEqual(user.getId(),
				this.accounts.personalIds(user.getId()), start);
	}

	@Transactional
	Trade update(UUID userId, UUID id, TradeRequest request) {
		Trade trade = getChangeable(userId, id);
		if (trade.getVersion() != request.version()) {
			throw ApiException.conflict("The trade was changed by another request.");
		}
		LocalDate oldDate = trade.getTradingDate();
		apply(trade, userId, request);
		Trade saved = this.trades.saveAndFlush(trade);
		this.tags.replace(userId, id, request.tagIds());
		summarize(saved, oldDate);
		return saved;
	}

	/** Returns the key of the screenshot that is no longer needed, if there was one. */
	@Transactional
	Optional<String> delete(UUID userId, UUID id) {
		Trade trade = getChangeable(userId, id);
		Optional<String> key = Optional.ofNullable(trade.getScreenshotKey());
		trade.delete(this.clock.instant());
		this.trades.saveAndFlush(trade);
		summarize(trade, null);
		this.trades.setScreenshotKey(id, userId, null);
		return key;
	}

	@Transactional(readOnly = true)
	void checkChangeable(UUID userId, UUID id) {
		checkChangeable(this.accounts.get(userId, get(userId, id).getAccountId()));
	}

	/**
	 * Sets or, with null, removes the screenshot. Returns the key that is no longer needed, if there was
	 * one. The lock makes sure that of two uploads at once, each earlier key is returned exactly once.
	 */
	@Transactional
	Optional<String> replaceScreenshot(UUID userId, UUID id, @Nullable String key) {
		Trade trade = getChangeable(userId, id);
		Optional<String> old = Optional.ofNullable(trade.getScreenshotKey());
		this.trades.setScreenshotKey(id, userId, key);
		return old;
	}

	/** Locks the account, then the trade. */
	private Trade getChangeable(UUID userId, UUID id) {
		UUID accountId = this.trades.findAccountId(id, userId).orElseThrow(TradeService::unknownTrade);
		checkChangeable(this.accounts.getAndLock(userId, accountId));
		return this.trades.findAndLock(id, userId).orElseThrow(TradeService::unknownTrade);
	}

	/** Recalculates the day of a trade and, if it moved, its old day. */
	private void summarize(Trade trade, @Nullable LocalDate oldDate) {
		Set<LocalDate> dates = new TreeSet<>();
		if (trade.getTradingDate() != null) {
			dates.add(trade.getTradingDate());
		}
		if (oldDate != null) {
			dates.add(oldDate);
		}
		for (LocalDate date : dates) {
			this.summaries.store(trade.getUserId(), trade.getAccountId(), date,
					this.trades.totals(trade.getUserId(), trade.getAccountId(), date));
		}
	}

	private static ApiException unknownTrade() {
		return ApiException.notFound("Trade not found.");
	}

	private static void checkChangeable(Account account) {
		if (account.isArchived()) {
			throw ApiException.conflict("The account of this trade is archived.");
		}
		if (account.getType() != AccountType.PERSONAL) {
			throw ApiException.conflict("Trades of a demo account cannot be changed by hand.");
		}
	}

	private void apply(Trade trade, UUID userId, TradeRequest input) {
		Instant now = this.clock.instant();
		checkTimes(input, now.plus(CLOCK_DIFFERENCE));
		if (!input.isClosed()) {
			trade.update(input, null, null, now);
			return;
		}
		User user = this.users.get(userId);
		trade.update(input,
				PnlCalculator.netPnl(input.side(), input.lot(), input.entryPrice(), input.exitPrice(), input.fees()),
				TradingDateCalculator.tradingDate(input.closedAt(), ZoneId.of(user.getTimezone()),
						user.getDayCutoff()),
				now);
	}

	private static void checkTimes(TradeRequest input, Instant latest) {
		if (input.openedAt().isBefore(EARLIEST)) {
			throw ApiException.invalid("openedAt", "must not be before 2000");
		}
		if (input.openedAt().isAfter(latest)) {
			throw ApiException.invalid("openedAt", "must not be in the future");
		}
		if (input.exitPrice() != null && input.closedAt() == null) {
			throw ApiException.invalid("closedAt", "is needed to close the trade");
		}
		if (input.exitPrice() == null && input.closedAt() != null) {
			throw ApiException.invalid("exitPrice", "is needed to close the trade");
		}
		if (input.closedAt() != null && input.closedAt().isAfter(latest)) {
			throw ApiException.invalid("closedAt", "must not be in the future");
		}
		if (input.closedAt() != null && input.closedAt().isBefore(input.openedAt())) {
			throw ApiException.invalid("closedAt", "must not be before the trade was opened");
		}
	}

}
