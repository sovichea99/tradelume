package com.tradelume.analytics;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.tradelume.account.AccountCurrency;

record EquityCurveResponse(UUID accountId, AccountCurrency currency, BigDecimal startBalance,
		List<EquityCurve.Point> points) {
}
