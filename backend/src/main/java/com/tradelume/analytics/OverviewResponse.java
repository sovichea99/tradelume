package com.tradelume.analytics;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.tradelume.account.AccountCurrency;

record OverviewResponse(UUID accountId, AccountCurrency currency, @JsonUnwrapped Statistics statistics) {
}
