package com.tradelume.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tradelume.analytics.BreakdownResponse.Group;
import com.tradelume.trade.OpenedTrade;
import com.tradelume.trade.TagRef;
import com.tradelume.trade.TagType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class BreakdownTests {

	private static final ZoneId PHNOM_PENH = ZoneId.of("Asia/Phnom_Penh");

	@ParameterizedTest
	@CsvSource({ "00:00:00, ASIA", "06:59:59.999999, ASIA", "07:00:00, LONDON", "12:59:59, LONDON",
			"13:00:00, NEW_YORK", "20:59:59, NEW_YORK", "21:00:00, OFF", "23:59:59, OFF" })
	void sessions(String time, String session) {
		assertThat(Breakdown.bySession(List.of(trade("2026-01-05T" + time + "Z", "1")))).singleElement()
			.extracting(Group::key)
			.isEqualTo(session);
	}

	@Test
	void sessionsAreInOrderAndAddUp() {
		List<Group> groups = Breakdown.bySession(List.of(trade("2026-01-05T22:00:00Z", "-5"),
				trade("2026-01-05T01:00:00Z", "10"), trade("2026-01-06T02:00:00Z", "-4"), trade("2026-01-07T03:00:00Z", "0"),
				trade("2026-01-05T14:00:00Z", "0")));
		assertThat(groups).extracting(Group::key).containsExactly("ASIA", "NEW_YORK", "OFF");
		Group asia = groups.getFirst();
		assertThat(asia.name()).isNull();
		assertThat(asia.tradeCount()).isEqualTo(3);
		assertThat(asia.wins()).isOne();
		assertThat(asia.losses()).isOne();
		assertThat(asia.breakEven()).isOne();
		assertThat(asia.pnl()).isEqualTo("6.00");
		assertThat(asia.winRate()).isEqualTo("50.00");
		assertThat(asia.avgPnl()).isEqualTo("2.00");
		// Only a break-even trade
		assertThat(groups.get(1).winRate()).isNull();
		assertThat(groups.get(1).avgPnl()).isEqualTo("0.00");
	}

	@Test
	void weekdaysUseTheTimezoneAndStartOnMonday() {
		// Sunday 17:00Z is Monday 00:00 in Phnom Penh. 2026-01-04 is a Sunday.
		List<OpenedTrade> trades = List.of(trade("2026-01-04T17:00:00Z", "1"), trade("2026-01-04T16:59:59Z", "2"),
				trade("2026-01-07T10:00:00Z", "3"));
		assertThat(Breakdown.byWeekday(trades, PHNOM_PENH)).extracting(Group::key)
			.containsExactly("MONDAY", "WEDNESDAY", "SUNDAY");
		assertThat(Breakdown.byWeekday(trades, ZoneId.of("UTC"))).extracting(Group::key)
			.containsExactly("WEDNESDAY", "SUNDAY");
	}

	@Test
	void hoursUseTheTimezone() {
		List<OpenedTrade> trades = List.of(trade("2026-01-05T17:30:00Z", "1"), trade("2026-01-05T01:59:59Z", "2"),
				trade("2026-01-05T16:00:00Z", "3"));
		assertThat(Breakdown.byHour(trades, PHNOM_PENH)).extracting(Group::key).containsExactly("00", "08", "23");
		assertThat(Breakdown.byHour(List.of(trade("2026-01-05T00:00:00Z", "1")), ZoneId.of("Asia/Kathmandu")))
			.extracting(Group::key)
			.containsExactly("05");
	}

	@Test
	void hoursFollowDaylightSavingTime() {
		List<OpenedTrade> trades = List.of(trade("2026-03-06T14:30:00Z", "1"), trade("2026-03-09T14:30:00Z", "1"));
		assertThat(Breakdown.byHour(trades, ZoneId.of("America/New_York"))).extracting(Group::key)
			.containsExactly("09", "10");
	}

	@Test
	void tagsAreOrderedByPnlWithNoneLast() {
		TagRef small = tag("Small");
		TagRef big = tag("Big");
		TagRef loser = tag("Loser");
		OpenedTrade both = trade("2026-01-05T10:00:00Z", "30");
		OpenedTrade onlyBig = trade("2026-01-05T10:00:00Z", "20");
		OpenedTrade lost = trade("2026-01-05T10:00:00Z", "-70");
		OpenedTrade none = trade("2026-01-05T10:00:00Z", "500");
		List<Group> groups = Breakdown.byTag(List.of(none, lost, both, onlyBig),
				Map.of(both.id(), List.of(small, big), onlyBig.id(), List.of(big), lost.id(), List.of(loser)));

		assertThat(groups).extracting(Group::name).containsExactly("Big", "Small", "Loser", null);
		assertThat(groups).extracting(Group::key)
			.containsExactly(big.id().toString(), small.id().toString(), loser.id().toString(), null);
		assertThat(groups).extracting(Group::pnl)
			.containsExactly(new BigDecimal("50.00"), new BigDecimal("30.00"), new BigDecimal("-70.00"),
					new BigDecimal("500.00"));
		assertThat(groups.getFirst().avgPnl()).isEqualTo("25.00");
	}

	@Test
	void equalTagsAreOrderedByName() {
		TagRef b = tag("b");
		TagRef a = tag("A");
		OpenedTrade trade = trade("2026-01-05T10:00:00Z", "30");
		assertThat(Breakdown.byTag(List.of(trade), Map.of(trade.id(), List.of(b, a)))).extracting(Group::name)
			.containsExactly("A", "b");
	}

	@Test
	void nothing() {
		assertThat(Breakdown.bySession(List.of())).isEmpty();
		assertThat(Breakdown.byTag(List.of(), Map.of())).isEmpty();
	}

	@Test
	void roundsHalfUp() {
		List<OpenedTrade> trades = new ArrayList<>();
		for (String pnl : List.of("1", "1", "-0.5")) {
			trades.add(trade("2026-01-05T10:00:00Z", pnl));
		}
		Group group = Breakdown.bySession(trades).getFirst();
		assertThat(group.winRate()).isEqualTo("66.67");
		assertThat(group.avgPnl()).isEqualTo("0.50");
		assertThat(Breakdown.bySession(List.of(trade("2026-01-05T10:00:00Z", "0.00001"), trade("2026-01-05T10:00:00Z", "0.00002")))
			.getFirst()
			.avgPnl()).isEqualTo("0.00002");
	}

	private static OpenedTrade trade(String openedAt, String pnl) {
		return new OpenedTrade(UUID.randomUUID(), Instant.parse(openedAt), new BigDecimal(pnl));
	}

	private static TagRef tag(String name) {
		return new TagRef(UUID.randomUUID(), TagType.SETUP, name);
	}

}
