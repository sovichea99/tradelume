package com.tradelume.risk;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** The prices follow the trade price rules. */
record LotSizeRequest(
		@NotNull @Positive @DecimalMax("1000000000") @Digits(integer = 10, fraction = 5) BigDecimal accountBalance,
		@NotNull @Positive @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal riskPercent,
		@NotNull @Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal entryPrice,
		@NotNull @Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal stopLoss) {
}
