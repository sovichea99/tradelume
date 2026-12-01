package com.tradelume.analytics;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.AccountCurrency;
import org.jspecify.annotations.Nullable;

record BreakdownResponse(UUID accountId, AccountCurrency currency, String by, List<Group> groups) {

	record Group(@Nullable String key, @Nullable String name, int tradeCount, int wins, int losses, int breakEven,
			BigDecimal pnl, @Nullable BigDecimal winRate, BigDecimal avgPnl) {
	}

}
