package com.tradelume.account;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

record UpdateAccountRequest(
		@NotBlank @Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String name,
		@Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String broker,
		@PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal startBalance) {

	UpdateAccountRequest {
		name = (name != null) ? name.strip() : null;
		broker = (broker == null || broker.isBlank()) ? null : broker.strip();
	}

}
