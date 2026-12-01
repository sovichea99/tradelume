package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A closed trade, by the moment it was opened. */
public record OpenedTrade(UUID id, Instant openedAt, BigDecimal pnl) {
}
