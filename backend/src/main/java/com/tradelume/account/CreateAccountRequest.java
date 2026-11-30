package com.tradelume.account;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

record CreateAccountRequest(@NotNull AccountType type, @NotNull AccountCurrency currency,
		@NotBlank @Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String name,
		@Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String broker,
		@NotNull @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal startBalance, Integer leverage) {

	CreateAccountRequest {
		name = (name != null) ? name.strip() : null;
		broker = (broker == null || broker.isBlank()) ? null : broker.strip();
	}

}
