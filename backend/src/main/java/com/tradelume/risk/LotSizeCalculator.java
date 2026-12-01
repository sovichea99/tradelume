package com.tradelume.risk;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import com.tradelume.common.error.ApiException;

/**
 * The lot that loses a chosen share of the balance at the stop, see docs/ARCHITECTURE.md. The same formula
 * serves dollar and cent accounts: a balance in cents gives cent lots and amounts in cents.
 */
final class LotSizeCalculator {

	/** Risking more than this percent of the balance on one trade is warned about; exactly this is not. */
	static final BigDecimal HIGH_RISK_PERCENT = BigDecimal.valueOf(2);

	/** Ounces in one lot. */
	private static final BigDecimal CONTRACT_SIZE = BigDecimal.valueOf(100);

	private static final BigDecimal MIN_LOT = new BigDecimal("0.01");

	private static final BigDecimal MAX_LOT = new BigDecimal("1000.00");

	private static final int LOT_SCALE = 2;

	private static final int MONEY_SCALE = 2;

	private LotSizeCalculator() {
	}

	/**
	 * The lot is taken from the exact risk amount, not the rounded one, and rounded down, so that the loss at
	 * the stop is never more than the user chose to risk. Warnings are in the order of {@link LotSizeWarning}.
	 */
	static LotSize calculate(BigDecimal accountBalance, BigDecimal riskPercent, BigDecimal entryPrice,
			BigDecimal stopLoss) {
		if (entryPrice.compareTo(stopLoss) == 0) {
			throw ApiException.invalid("stopLoss", "must not equal entryPrice");
		}
		BigDecimal riskAmount = accountBalance.multiply(riskPercent).movePointLeft(2);
		BigDecimal lossPerLot = entryPrice.subtract(stopLoss).abs().multiply(CONTRACT_SIZE);
		BigDecimal lot = riskAmount.divide(lossPerLot, LOT_SCALE, RoundingMode.DOWN);
		List<LotSizeWarning> warnings = new ArrayList<>();
		if (lot.compareTo(MIN_LOT) < 0) {
			lot = BigDecimal.ZERO.setScale(LOT_SCALE);
			warnings.add(LotSizeWarning.BELOW_MIN_LOT);
		}
		else if (lot.compareTo(MAX_LOT) > 0) {
			lot = MAX_LOT;
			warnings.add(LotSizeWarning.ABOVE_MAX_LOT);
		}
		if (riskPercent.compareTo(HIGH_RISK_PERCENT) > 0) {
			warnings.add(LotSizeWarning.HIGH_RISK);
		}
		BigDecimal actualRisk = lot.multiply(lossPerLot);
		return new LotSize(lot, money(riskAmount), money(actualRisk), List.copyOf(warnings));
	}

	private static BigDecimal money(BigDecimal amount) {
		return amount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
	}

	record LotSize(BigDecimal lot, BigDecimal riskAmount, BigDecimal actualRisk, List<LotSizeWarning> warnings) {
	}

}
