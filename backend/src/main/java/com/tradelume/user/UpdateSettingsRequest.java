package com.tradelume.user;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

record UpdateSettingsRequest(
		@NotBlank @Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String displayName,
		@NotNull @IanaTimezone String timezone,
		@NotNull @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "must be a time such as 17:00") String dayCutoff,
		@Positive @Digits(integer = 13, fraction = 2) BigDecimal dailyLossLimit,
		@Min(1) @Max(1000) Integer maxTradesPerDay) {

	UpdateSettingsRequest {
		displayName = (displayName != null) ? displayName.strip() : null;
	}

}
