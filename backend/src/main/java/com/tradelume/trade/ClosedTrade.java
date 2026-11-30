package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** What statistics need to know about a closed trade. */
public record ClosedTrade(Instant closedAt, LocalDate tradingDate, BigDecimal pnl) {
}
