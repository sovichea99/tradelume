package com.tradelume.billing;

import com.tradelume.common.error.ApiException;
import com.tradelume.user.Plan;
import org.springframework.stereotype.Service;

/**
 * The only place that knows the limits of a plan. Callers count what is used, after locking the user so
 * that two requests cannot both take the last place.
 */
@Service
public class PlanLimitService {

	private final PlanProperties plans;

	PlanLimitService(PlanProperties plans) {
		this.plans = plans;
	}

	/** Null means unlimited. */
	public Integer tradesPerMonth(Plan plan) {
		return this.plans.of(plan).tradesPerMonth();
	}

	/** Null means unlimited. */
	public Integer personalAccounts(Plan plan) {
		return this.plans.of(plan).personalAccounts();
	}

	/** Throws if there is no room for one more trade. */
	public void checkTradesThisMonth(Plan plan, long used) {
		check(plan, used, tradesPerMonth(plan), "trades per month");
	}

	/** Throws if there is no room for one more active personal account. */
	public void checkPersonalAccounts(Plan plan, long used) {
		check(plan, used, personalAccounts(plan), "personal accounts");
	}

	private static void check(Plan plan, long used, Integer limit, String what) {
		if (limit != null && used >= limit) {
			String name = (plan == Plan.PRO) ? "Pro" : "Free";
			throw ApiException.planLimit("The %s plan allows %d %s.".formatted(name, limit, what));
		}
	}

}
