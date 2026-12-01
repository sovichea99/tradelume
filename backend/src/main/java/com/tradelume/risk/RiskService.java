package com.tradelume.risk;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountCurrency;
import com.tradelume.account.AccountService;
import com.tradelume.common.Decimals;
import com.tradelume.summary.SummaryService;
import com.tradelume.trade.TradeService;
import com.tradelume.trade.TradingDateCalculator;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Compares the day of a trader with their own limits. One trader has one day, so all personal accounts count together. */
@Service
public class RiskService {

	private final UserService users;

	private final AccountService accounts;

	private final SummaryService summaries;

	private final TradeService trades;

	private final Clock clock;

	RiskService(UserService users, AccountService accounts, SummaryService summaries, TradeService trades,
			Clock clock) {
		this.users = users;
		this.accounts = accounts;
		this.summaries = summaries;
		this.trades = trades;
		this.clock = clock;
	}

	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	RiskStatus status(UUID userId) {
		User user = this.users.get(userId);
		ZoneId timezone = ZoneId.of(user.getTimezone());
		LocalTime cutoff = user.getDayCutoff();
		LocalDate today = TradingDateCalculator.tradingDate(this.clock.instant(), timezone, cutoff);
		Instant start = TradingDateCalculator.start(today, timezone, cutoff);
		Instant end = TradingDateCalculator.start(today.plusDays(1), timezone, cutoff);
		// An account that was archived during the day still had its losses.
		List<Account> personal = this.accounts.personal(userId);

		BigDecimal pnl = pnl(personal, this.summaries.pnlByAccount(userId, today));
		BigDecimal loss = pnl.negate().max(BigDecimal.ZERO);
		long opened = this.trades.countOpened(userId, personal.stream().map(Account::getId).toList(), start, end);
		BigDecimal lossLimit = user.getDailyLossLimit();
		Integer maxTrades = user.getMaxTradesPerDay();
		return new RiskStatus(today, end, Decimals.trim(pnl), Decimals.trim(loss), Decimals.trim(lossLimit),
				LimitLevel.of(loss, lossLimit), opened, maxTrades, LimitLevel.of(BigDecimal.valueOf(opened),
						(maxTrades != null) ? BigDecimal.valueOf(maxTrades) : null));
	}

	private static BigDecimal pnl(List<Account> personal, Map<UUID, BigDecimal> byAccount) {
		BigDecimal dollars = BigDecimal.ZERO;
		for (Account account : personal) {
			BigDecimal pnl = byAccount.getOrDefault(account.getId(), BigDecimal.ZERO);
			dollars = dollars.add((account.getCurrency() == AccountCurrency.USC) ? pnl.movePointLeft(2) : pnl);
		}
		return dollars;
	}

}
