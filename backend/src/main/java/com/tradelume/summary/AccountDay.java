package com.tradelume.summary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The totals of one account and day. */
public record AccountDay(UUID accountId, LocalDate date, BigDecimal pnl, long tradeCount, long wins, long losses) {
}
