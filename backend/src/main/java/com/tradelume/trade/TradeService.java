package com.tradelume.trade;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountService;
import com.tradelume.account.AccountType;
import com.tradelume.billing.PlanLimitService;
import com.tradelume.common.error.ApiException;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TradeService {

	private static final Instant EARLIEST = Instant.parse("2000-01-01T00:00:00Z");

	private static final Duration CLOCK_DIFFERENCE = Duration.ofMinutes(1);

	private static final int MIN_YEAR = 2000;

	private static final int MAX_YEAR = 2100;

	private final TradeRepository trades;

	private final AccountService accounts;

	private final UserService users;

	private final PlanLimitService planLimits;

	private final Clock clock;

	TradeService(TradeRepository trades, AccountService accounts, UserService users,
			PlanLimitService planLimits, Clock clock) {
		this.trades = trades;
		this.accounts = accounts;
		this.users = users;
		this.planLimits = planLimits;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	Page<Trade> list(UUID userId, TradeFilter filter, int page, int size) {
		checkDates(filter);
		User user = this.users.get(userId);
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

	@Transactional(readOnly = true)
	Trade get(UUID userId, UUID id) {
		return this.trades.findByIdAndUserIdAndDeletedAtIsNull(id, userId)
			.orElseThrow(() -> ApiException.notFound("Trade not found."));
	}

	@Transactional
	Trade create(UUID userId, TradeRequest request) {
		User user = this.users.getAndLock(userId);
		Account account = this.accounts.getActive(userId, request.accountId());
		if (account.getType() != AccountType.PERSONAL) {
			throw ApiException.invalid("accountId", "must be a personal account");
		}
		Trade trade = new Trade(userId, account.getId(), this.clock.instant());
		apply(trade, userId, request);
		this.planLimits.checkTradesThisMonth(user.getPlan(), countAddedThisMonth(user));
		return this.trades.saveAndFlush(trade);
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
		apply(trade, userId, request);
		return this.trades.saveAndFlush(trade);
	}

	@Transactional
	void delete(UUID userId, UUID id) {
		Trade trade = getChangeable(userId, id);
		trade.delete(this.clock.instant());
		this.trades.saveAndFlush(trade);
	}

	private Trade getChangeable(UUID userId, UUID id) {
		Trade trade = get(userId, id);
		Account account = this.accounts.get(userId, trade.getAccountId());
		if (account.isArchived()) {
			throw ApiException.conflict("The account of this trade is archived.");
		}
		if (account.getType() != AccountType.PERSONAL) {
			throw ApiException.conflict("Trades of a demo account cannot be changed by hand.");
		}
		return trade;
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

	private static void checkDates(TradeFilter filter) {
		checkYear("from", filter.from());
		checkYear("to", filter.to());
		if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
			throw ApiException.invalid("to", "must not be before from");
		}
	}

	private static void checkYear(String field, LocalDate date) {
		if (date != null && (date.getYear() < MIN_YEAR || date.getYear() > MAX_YEAR)) {
			throw ApiException.invalid(field, "must be between 2000 and 2100");
		}
	}

}
