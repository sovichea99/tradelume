package com.tradelume.user;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Published while the transaction that changes the setting is still open, and the user is locked. Whoever
 * handles it takes part in that transaction.
 */
public record TradingDayChanged(UUID userId, ZoneId timezone, LocalTime cutoff) {
}
