package com.tradelume.trade;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The profit or loss of a closed XAU/USD trade, see docs/ARCHITECTURE.md. The result is in the currency
 * of the account: a cent lot is 1/100 of a lot and an amount in cents is 100 times one in dollars, so the
 * same formula serves both.
 */
public final class PnlCalculator {

	/** Ounces in one lot. */
	private static final BigDecimal CONTRACT_SIZE = BigDecimal.valueOf(100);

	private static final int SCALE = 5;

	private PnlCalculator() {
	}

	/**
	 * Net profit or loss. Rounded once, at the end, so that rounding errors cannot add up.
	 * @param fees positive for a cost, negative for a credit
	 */
	public static BigDecimal netPnl(TradeSide side, BigDecimal lot, BigDecimal entryPrice, BigDecimal exitPrice,
			BigDecimal fees) {
		BigDecimal move = switch (side) {
			case BUY -> exitPrice.subtract(entryPrice);
			case SELL -> entryPrice.subtract(exitPrice);
		};
		return move.multiply(lot).multiply(CONTRACT_SIZE).subtract(fees).setScale(SCALE, RoundingMode.HALF_UP);
	}

}
