package com.tradelume.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

import com.tradelume.analytics.BreakdownResponse.Group;
import com.tradelume.common.Decimals;
import com.tradelume.trade.OpenedTrade;
import com.tradelume.trade.TagRef;
import org.jspecify.annotations.Nullable;

/** Groups closed trades, see docs/ARCHITECTURE.md. */
final class Breakdown {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private static final int RATIO_SCALE = 2;

	private static final int MONEY_SCALE = 5;

	private Breakdown() {
	}

	static List<Group> bySession(List<OpenedTrade> trades) {
		return inOrder(trades, (trade) -> Session.of(trade.openedAt()), Session::name);
	}

	static List<Group> byWeekday(List<OpenedTrade> trades, ZoneId timezone) {
		return inOrder(trades, (trade) -> trade.openedAt().atZone(timezone).getDayOfWeek(), Enum::name);
	}

	static List<Group> byHour(List<OpenedTrade> trades, ZoneId timezone) {
		return inOrder(trades, (trade) -> trade.openedAt().atZone(timezone).getHour(), "%02d"::formatted);
	}

	/** A trade counts in each of its tags. Trades without one come last. */
	static List<Group> byTag(List<OpenedTrade> trades, Map<UUID, List<TagRef>> tags) {
		Map<UUID, String> names = new HashMap<>();
		Map<UUID, Totals> totals = new HashMap<>();
		Totals none = new Totals();
		for (OpenedTrade trade : trades) {
			List<TagRef> own = tags.getOrDefault(trade.id(), List.of());
			for (TagRef tag : own) {
				names.put(tag.id(), tag.name());
				totals.computeIfAbsent(tag.id(), (id) -> new Totals()).add(trade.pnl());
			}
			if (own.isEmpty()) {
				none.add(trade.pnl());
			}
		}
		List<Group> groups = new ArrayList<>();
		totals.forEach((id, total) -> groups.add(total.toGroup(id.toString(), names.get(id))));
		groups.sort(Comparator.comparing(Group::pnl)
			.reversed()
			.thenComparing(Group::name, String.CASE_INSENSITIVE_ORDER)
			.thenComparing(Group::key));
		if (none.count > 0) {
			groups.add(none.toGroup(null, null));
		}
		return groups;
	}

	private static <K extends Comparable<? super K>> List<Group> inOrder(List<OpenedTrade> trades,
			Function<OpenedTrade, K> grouping, Function<K, String> naming) {
		Map<K, Totals> totals = new TreeMap<>();
		for (OpenedTrade trade : trades) {
			totals.computeIfAbsent(grouping.apply(trade), (key) -> new Totals()).add(trade.pnl());
		}
		List<Group> groups = new ArrayList<>();
		totals.forEach((key, total) -> groups.add(total.toGroup(naming.apply(key), null)));
		return groups;
	}

	/** Fixed hours in UTC. */
	enum Session {

		ASIA, LONDON, NEW_YORK, OFF;

		private static final int LONDON_OPENS = 7;

		private static final int NEW_YORK_OPENS = 13;

		private static final int NEW_YORK_CLOSES = 21;

		static Session of(Instant moment) {
			int hour = moment.atZone(ZoneOffset.UTC).getHour();
			if (hour < LONDON_OPENS) {
				return ASIA;
			}
			if (hour < NEW_YORK_OPENS) {
				return LONDON;
			}
			return (hour < NEW_YORK_CLOSES) ? NEW_YORK : OFF;
		}

	}

	private static final class Totals {

		private int count;

		private int wins;

		private int losses;

		private BigDecimal pnl = BigDecimal.ZERO;

		void add(BigDecimal amount) {
			this.count++;
			this.wins += (amount.signum() > 0) ? 1 : 0;
			this.losses += (amount.signum() < 0) ? 1 : 0;
			this.pnl = this.pnl.add(amount);
		}

		Group toGroup(@Nullable String key, @Nullable String name) {
			int decided = this.wins + this.losses;
			BigDecimal winRate = (decided == 0) ? null
					: BigDecimal.valueOf(this.wins)
						.multiply(HUNDRED)
						.divide(BigDecimal.valueOf(decided), RATIO_SCALE, RoundingMode.HALF_UP);
			BigDecimal average = this.pnl.divide(BigDecimal.valueOf(this.count), MONEY_SCALE, RoundingMode.HALF_UP);
			return new Group(key, name, this.count, this.wins, this.losses, this.count - decided,
					Decimals.trim(this.pnl), winRate, Decimals.trim(average));
		}

	}

}
