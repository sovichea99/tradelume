package com.tradelume.analytics;

import java.time.LocalDate;
import java.util.UUID;

import com.tradelume.common.DateRange;
import com.tradelume.common.error.ApiException;
import com.tradelume.common.security.CurrentUserId;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/analytics", version = "1")
class AnalyticsController {

	private final AnalyticsService analytics;

	AnalyticsController(AnalyticsService analytics) {
		this.analytics = analytics;
	}

	@GetMapping("/overview")
	OverviewResponse overview(@CurrentUserId UUID userId, @RequestParam UUID accountId,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
		return this.analytics.overview(userId, accountId, DateRange.check(from, to));
	}

	@GetMapping("/equity-curve")
	EquityCurveResponse equityCurve(@CurrentUserId UUID userId, @RequestParam UUID accountId,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
		return this.analytics.equityCurve(userId, accountId, DateRange.check(from, to));
	}

	@GetMapping("/breakdown")
	BreakdownResponse breakdown(@CurrentUserId UUID userId, @RequestParam UUID accountId, @RequestParam String by,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
		BreakdownBy grouping = BreakdownBy.of(by)
			.orElseThrow(() -> ApiException.invalid("by", "must be one of session, weekday, hour, setup, mistake"));
		return this.analytics.breakdown(userId, accountId, grouping, DateRange.check(from, to));
	}

}
