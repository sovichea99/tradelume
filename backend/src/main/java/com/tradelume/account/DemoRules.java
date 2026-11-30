package com.tradelume.account;

import java.math.BigDecimal;

import com.tradelume.common.error.ApiException;

/** What a user may choose for a demo account. */
final class DemoRules {

	private static final int MIN_LEVERAGE = 100;

	private static final int MAX_LEVERAGE = 2000;

	private DemoRules() {
	}

	static void check(CreateAccountRequest request) {
		if (request.broker() != null) {
			throw ApiException.invalid("broker", "must be empty for a demo account");
		}
		BigDecimal min = new BigDecimal((request.currency() == AccountCurrency.USC) ? "1000" : "10");
		BigDecimal max = new BigDecimal((request.currency() == AccountCurrency.USC) ? "10000" : "1000");
		if (request.startBalance().compareTo(min) < 0 || request.startBalance().compareTo(max) > 0) {
			throw ApiException.invalid("startBalance", "must be between " + min + " and " + max);
		}
		if (request.leverage() == null || request.leverage() < MIN_LEVERAGE || request.leverage() > MAX_LEVERAGE) {
			throw ApiException.invalid("leverage", "must be between " + MIN_LEVERAGE + " and " + MAX_LEVERAGE);
		}
	}

}
