package com.tradelume.billing;

import com.tradelume.user.Plan;

record UsageResponse(Plan plan, Usage tradesThisMonth, Usage personalAccounts) {

	/** A null limit means unlimited. */
	record Usage(long used, Integer limit) {
	}

}
