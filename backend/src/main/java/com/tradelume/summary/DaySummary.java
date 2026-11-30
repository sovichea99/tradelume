package com.tradelume.summary;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DaySummary(LocalDate date, BigDecimal pnl, long tradeCount, long wins, long losses) {
}
