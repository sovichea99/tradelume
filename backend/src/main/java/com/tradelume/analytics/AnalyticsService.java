package com.tradelume.analytics;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountService;
import com.tradelume.common.DateRange;
import com.tradelume.common.Decimals;
import com.tradelume.trade.ClosedTrade;
import com.tradelume.trade.TradeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Reads everything from one snapshot, so that a trade saved in between cannot make the numbers disagree. */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AnalyticsService {

	private final AccountService accounts;

	private final TradeService trades;

	AnalyticsService(AccountService accounts, TradeService trades) {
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

	private BigDecimal startBalance(UUID userId, Account account, DateRange range) {
		return account.getStartBalance().add(this.trades.pnlBefore(userId, account.getId(), range));
	}

	private List<ClosedTrade> closed(UUID userId, Account account, DateRange range) {
		return this.trades.closed(userId, account.getId(), range);
	}

}
