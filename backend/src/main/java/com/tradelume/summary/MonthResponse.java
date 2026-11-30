package com.tradelume.summary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountCurrency;
import com.tradelume.common.Decimals;

record MonthResponse(UUID accountId, AccountCurrency currency, YearMonth month, LocalDate today, BigDecimal total,
		long tradeCount, long wins, long losses, long winningDays, long losingDays, List<DaySummary> days) {

	static MonthResponse of(Account account, YearMonth month, LocalDate today, List<DaySummary> days) {
		return new MonthResponse(account.getId(), account.getCurrency(), month, today,
				Decimals.trim(days.stream().map(DaySummary::pnl).reduce(BigDecimal.ZERO, BigDecimal::add)),
				days.stream().mapToLong(DaySummary::tradeCount).sum(), days.stream().mapToLong(DaySummary::wins).sum(),
				days.stream().mapToLong(DaySummary::losses).sum(),
				days.stream().filter((day) -> day.pnl().signum() > 0).count(),
				days.stream().filter((day) -> day.pnl().signum() < 0).count(), days);
	}

}
