package com.tradelume.billing;

import com.tradelume.user.Plan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.plans")
record PlanProperties(@NotNull @Valid Limits free, @NotNull @Valid Limits pro) {

	Limits of(Plan plan) {
		return switch (plan) {
			case FREE -> this.free;
			case PRO -> this.pro;
		};
	}

	/** Null means unlimited. */
	record Limits(@PositiveOrZero Integer tradesPerMonth, @PositiveOrZero Integer personalAccounts) {
	}

}
