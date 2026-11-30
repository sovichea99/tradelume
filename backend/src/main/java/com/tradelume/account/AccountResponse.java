package com.tradelume.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.tradelume.common.Decimals;

record AccountResponse(UUID id, AccountType type, AccountCurrency currency, String name, String broker,
		BigDecimal startBalance, Integer leverage, Instant createdAt) {

	static AccountResponse of(Account account) {
		return new AccountResponse(account.getId(), account.getType(), account.getCurrency(), account.getName(),
				account.getBroker(), Decimals.trim(account.getStartBalance()), account.getLeverage(),
				account.getCreatedAt());
	}

}
