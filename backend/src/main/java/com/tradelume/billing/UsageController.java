package com.tradelume.billing;

import java.util.UUID;

import com.tradelume.account.AccountService;
import com.tradelume.billing.UsageResponse.Usage;
import com.tradelume.common.security.CurrentUserId;
import com.tradelume.trade.TradeService;
import com.tradelume.user.Plan;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/me/usage", version = "1")
class UsageController {

	private final UserService users;

	private final TradeService trades;

	private final AccountService accounts;

	private final PlanLimitService limits;

	UsageController(UserService users, TradeService trades, AccountService accounts, PlanLimitService limits) {
		this.users = users;
		this.trades = trades;
		this.accounts = accounts;
		this.limits = limits;
	}

	@GetMapping
	UsageResponse get(@CurrentUserId UUID userId) {
		User user = this.users.get(userId);
		Plan plan = user.getPlan();
		return new UsageResponse(plan,
				new Usage(this.trades.countAddedThisMonth(user), this.limits.tradesPerMonth(plan)),
				new Usage(this.accounts.countActivePersonal(userId), this.limits.personalAccounts(plan)));
	}

}
