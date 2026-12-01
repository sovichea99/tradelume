package com.tradelume.analytics;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountService;
import com.tradelume.common.DateRange;
import com.tradelume.common.Decimals;
import com.tradelume.trade.ClosedTrade;
import com.tradelume.trade.OpenedTrade;
import com.tradelume.trade.TagType;
import com.tradelume.trade.TradeService;
import com.tradelume.user.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Reads everything from one snapshot, so that a trade saved in between cannot make the numbers disagree. */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AnalyticsService {

	private final AccountService accounts;

	private final TradeService trades;

	private final UserService users;

	AnalyticsService(AccountService accounts, TradeService trades, UserService users) {
		this.users = users;
		this.accounts = accounts;
		this.trades = trades;
	}

	OverviewResponse overview(UUID userId, UUID accountId, DateRange range) {
		Account account = this.accounts.get(userId, accountId);
		return new OverviewResponse(account.getId(), account.getCurrency(),
				Statistics.of(startBalance(userId, account, range), closed(userId, account, range)));
	}

	EquityCurveResponse equityCurve(UUID userId, UUID accountId, DateRange range) {
		Account account = this.accounts.get(userId, accountId);
		BigDecimal start = startBalance(userId, account, range);
		return new EquityCurveResponse(account.getId(), account.getCurrency(), Decimals.trim(start),
				EquityCurve.of(start, closed(userId, account, range)));
	}

	BreakdownResponse breakdown(UUID userId, UUID accountId, BreakdownBy by, DateRange range) {
		Account account = this.accounts.get(userId, accountId);
		ZoneId timezone = ZoneId.of(this.users.get(userId).getTimezone());
		List<OpenedTrade> closed = this.trades.closedByOpening(userId, accountId, range);
		List<BreakdownResponse.Group> groups = switch (by) {
			case SESSION -> Breakdown.bySession(closed);
			case WEEKDAY -> Breakdown.byWeekday(closed, timezone);
			case HOUR -> Breakdown.byHour(closed, timezone);
			case SETUP ->
				Breakdown.byTag(closed, this.trades.tagsOfClosed(userId, accountId, TagType.SETUP, range));
			case MISTAKE ->
				Breakdown.byTag(closed, this.trades.tagsOfClosed(userId, accountId, TagType.MISTAKE, range));
		};
		return new BreakdownResponse(account.getId(), account.getCurrency(), by.code(), groups);
	}

	private BigDecimal startBalance(UUID userId, Account account, DateRange range) {
		return account.getStartBalance().add(this.trades.pnlBefore(userId, account.getId(), range));
	}

	private List<ClosedTrade> closed(UUID userId, Account account, DateRange range) {
		return this.trades.closed(userId, account.getId(), range);
	}

}
