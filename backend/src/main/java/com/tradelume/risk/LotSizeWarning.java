package com.tradelume.risk;

/** In the order the contract lists them. */
enum LotSizeWarning {

	/** The lot is under 0.01, so no lot fits the risk. */
	BELOW_MIN_LOT,

	/** The lot is over 1000, the largest a trade can have. */
	ABOVE_MAX_LOT,

	/** More than {@link LotSizeCalculator#HIGH_RISK_PERCENT} percent of the balance is risked. */
	HIGH_RISK

}
