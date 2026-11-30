package com.tradelume.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.tradelume.common.Decimals;
import com.tradelume.trade.ClosedTrade;
import org.jspecify.annotations.Nullable;

/** The formulas of docs/ARCHITECTURE.md. Whatever cannot be calculated is null. */
record Statistics(BigDecimal startBalance, BigDecimal endBalance, BigDecimal totalPnl, int tradeCount, int wins,
		int losses, int breakEven, @Nullable BigDecimal winRate, @Nullable BigDecimal profitFactor,
		@Nullable BigDecimal avgWin, @Nullable BigDecimal avgLoss, Drawdown maxDrawdown, @Nullable Day bestDay,
		@Nullable Day worstDay) {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private static final int RATIO_SCALE = 2;

	private static final int MONEY_SCALE = 5;

	/** The trades are in the order they closed. */
	static Statistics of(BigDecimal startBalance, List<ClosedTrade> trades) {
		BigDecimal won = BigDecimal.ZERO;
		BigDecimal lost = BigDecimal.ZERO;
		int wins = 0;
		int losses = 0;
		BigDecimal equity = startBalance;
		BigDecimal peak = startBalance;
		BigDecimal deepest = BigDecimal.ZERO;
		BigDecimal deepestPeak = startBalance;
		Map<LocalDate, BigDecimal> days = new LinkedHashMap<>();
		for (ClosedTrade trade : trades) {
			if (trade.pnl().signum() > 0) {
				wins++;
				won = won.add(trade.pnl());
			}
			else if (trade.pnl().signum() < 0) {
				losses++;
				lost = lost.add(trade.pnl());
			}
			equity = equity.add(trade.pnl());
			peak = peak.max(equity);
			BigDecimal fall = peak.subtract(equity);
			if (fall.compareTo(deepest) > 0) {
				deepest = fall;
				deepestPeak = peak;
			}
			days.merge(trade.tradingDate(), trade.pnl(), BigDecimal::add);
		}
		Comparator<Map.Entry<LocalDate, BigDecimal>> byPnl = Map.Entry.comparingByValue();
		// Of equal days the earlier one
		Comparator<Map.Entry<LocalDate, BigDecimal>> earlier = Map.Entry.comparingByKey();
		return new Statistics(Decimals.trim(startBalance), Decimals.trim(equity),
				Decimals.trim(equity.subtract(startBalance)), trades.size(), wins, losses,
				trades.size() - wins - losses,
				ratio(BigDecimal.valueOf(wins).multiply(HUNDRED), BigDecimal.valueOf(wins + (long) losses)),
				ratio(won, lost.negate()), average(won, wins), average(lost, losses),
				new Drawdown(Decimals.trim(deepest),
						(deepestPeak.signum() > 0) ? ratio(deepest.multiply(HUNDRED), deepestPeak) : null),
				days.entrySet().stream().max(byPnl.thenComparing(earlier.reversed())).map(Day::of).orElse(null),
				days.entrySet().stream().min(byPnl.thenComparing(earlier)).map(Day::of).orElse(null));
	}

	private static @Nullable BigDecimal ratio(BigDecimal value, BigDecimal by) {
		return (by.signum() == 0) ? null : value.divide(by, RATIO_SCALE, RoundingMode.HALF_UP);
	}

	private static @Nullable BigDecimal average(BigDecimal sum, int count) {
		return (count == 0) ? null
				: Decimals.trim(sum.divide(BigDecimal.valueOf(count), MONEY_SCALE, RoundingMode.HALF_UP));
	}

	record Drawdown(BigDecimal amount, @Nullable BigDecimal percent) {
	}

	record Day(LocalDate date, BigDecimal pnl) {

		static Day of(Map.Entry<LocalDate, BigDecimal> entry) {
			return new Day(entry.getKey(), Decimals.trim(entry.getValue()));
		}

	}

}
