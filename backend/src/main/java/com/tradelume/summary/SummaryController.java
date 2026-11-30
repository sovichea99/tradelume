package com.tradelume.summary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

import com.tradelume.account.Account;
import com.tradelume.account.AccountService;
import com.tradelume.common.error.ApiException;
import com.tradelume.common.security.CurrentUserId;
import com.tradelume.trade.TradingDateCalculator;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/summary", version = "1")
class SummaryController {

	private static final int MIN_YEAR = 2000;

	private static final int MAX_YEAR = 2100;

	private final SummaryService summaries;

	private final AccountService accounts;

	private final UserService users;

	private final Clock clock;

	SummaryController(SummaryService summaries, AccountService accounts, UserService users, Clock clock) {
		this.summaries = summaries;
		this.accounts = accounts;
		this.users = users;
		this.clock = clock;
	}

	@GetMapping("/daily")
	MonthResponse daily(@CurrentUserId UUID userId, @RequestParam UUID accountId,
			@RequestParam(required = false) YearMonth month) {
		if (month != null && (month.getYear() < MIN_YEAR || month.getYear() > MAX_YEAR)) {
			throw ApiException.invalid("month", "must be between 2000-01 and 2100-12");
		}
		User user = this.users.get(userId);
		Account account = this.accounts.get(userId, accountId);
		LocalDate today = TradingDateCalculator.tradingDate(this.clock.instant(), ZoneId.of(user.getTimezone()),
				user.getDayCutoff());
		YearMonth shown = (month != null) ? month : YearMonth.from(today);
		return MonthResponse.of(account, shown, today, this.summaries.days(userId, accountId, shown));
	}

}
