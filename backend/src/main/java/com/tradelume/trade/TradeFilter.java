package com.tradelume.trade;

import java.time.LocalDate;
import java.util.UUID;

/** Every field is optional. The dates are trading dates, both inclusive. */
record TradeFilter(UUID accountId, TradeStatus status, TradeSide side, LocalDate from, LocalDate to, UUID tagId) {
}
