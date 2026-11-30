package com.tradelume.user;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import com.tradelume.common.Decimals;

record SettingsResponse(UUID id, String email, String displayName, String plan, String timezone, String dayCutoff,
		BigDecimal dailyLossLimit, Integer maxTradesPerDay) {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	static SettingsResponse of(User user) {
		return new SettingsResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getPlan(),
				user.getTimezone(), user.getDayCutoff().format(TIME), Decimals.trim(user.getDailyLossLimit()),
				user.getMaxTradesPerDay());
	}

}
