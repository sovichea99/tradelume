package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.tradelume.common.Decimals;

record TradeResponse(UUID id, UUID accountId, String symbol, TradeSide side, TradeStatus status, BigDecimal lot,
		BigDecimal entryPrice, BigDecimal exitPrice, BigDecimal stopLoss, BigDecimal takeProfit, BigDecimal fees,
		BigDecimal pnl, LocalDate tradingDate, Instant openedAt, Instant closedAt, String notes, String emotion,
		Short rating, List<TradeTags.TagRef> tags, boolean hasScreenshot, long version, Instant createdAt) {

	static TradeResponse of(Trade trade, List<TradeTags.TagRef> tags) {
		return new TradeResponse(trade.getId(), trade.getAccountId(), trade.getSymbol(), trade.getSide(),
				trade.getStatus(), Decimals.trim(trade.getLot()), Decimals.trim(trade.getEntryPrice()),
				Decimals.trim(trade.getExitPrice()), Decimals.trim(trade.getStopLoss()),
				Decimals.trim(trade.getTakeProfit()), Decimals.trim(trade.getFees()), Decimals.trim(trade.getPnl()),
				trade.getTradingDate(), trade.getOpenedAt(), trade.getClosedAt(), trade.getNotes(),
				trade.getEmotion(), trade.getRating(), tags, trade.getScreenshotKey() != null, trade.getVersion(), trade.getCreatedAt());
	}

}
