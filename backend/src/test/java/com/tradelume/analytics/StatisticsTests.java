package com.tradelume.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.tradelume.trade.ClosedTrade;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StatisticsTests {

	@Test
	void nothingToCalculate() {
		Statistics result = of("1000");
		assertThat(result.totalPnl()).isEqualTo("0.00");
		assertThat(result.endBalance()).isEqualTo("1000.00");
		assertThat(result.winRate()).isNull();
		assertThat(result.profitFactor()).isNull();
		assertThat(result.avgWin()).isNull();
		assertThat(result.avgLoss()).isNull();
		assertThat(result.bestDay()).isNull();
		assertThat(result.worstDay()).isNull();
		assertThat(result.maxDrawdown().amount()).isEqualTo("0.00");
		assertThat(result.maxDrawdown().percent()).isEqualTo("0.00");
	}

	/** 1000 → 1050 → 1010 → 1010 → 1030 → 980 → 1100 */
	@Test
	void mixed() {
		Statistics result = of("1000", "50", "-40", "0", "20", "-50", "120");
		assertThat(result.totalPnl()).isEqualTo("100.00");
		assertThat(result.endBalance()).isEqualTo("1100.00");
		assertThat(result.tradeCount()).isEqualTo(6);
		assertThat(result.wins()).isEqualTo(3);
		assertThat(result.losses()).isEqualTo(2);
		assertThat(result.breakEven()).isOne();
		// 3 of 5, the break-even trade does not count
		assertThat(result.winRate()).isEqualTo("60.00");
		// 190 / 90
		assertThat(result.profitFactor()).isEqualTo("2.11");
		assertThat(result.avgWin()).isEqualTo("63.33333");
		assertThat(result.avgLoss()).isEqualTo("-45.00");
		// From 1050 to 980
		assertThat(result.maxDrawdown().amount()).isEqualTo("70.00");
		assertThat(result.maxDrawdown().percent()).isEqualTo("6.67");
	}

	@Test
	void onlyWins() {
		Statistics result = of("1000", "10", "20");
		assertThat(result.winRate()).isEqualTo("100.00");
		assertThat(result.profitFactor()).isNull();
		assertThat(result.avgLoss()).isNull();
		assertThat(result.maxDrawdown().amount()).isEqualTo("0.00");
	}

	@Test
	void onlyLosses() {
		Statistics result = of("1000", "-10", "-20");
		assertThat(result.winRate()).isEqualTo("0.00");
		assertThat(result.profitFactor()).isEqualTo("0.00");
		assertThat(result.avgWin()).isNull();
		assertThat(result.avgLoss()).isEqualTo("-15.00");
		// The starting balance is the first peak
		assertThat(result.maxDrawdown().amount()).isEqualTo("30.00");
		assertThat(result.maxDrawdown().percent()).isEqualTo("3.00");
	}

	@Test
	void onlyBreakEven() {
		Statistics result = of("1000", "0", "0.00000");
		assertThat(result.breakEven()).isEqualTo(2);
		assertThat(result.winRate()).isNull();
		assertThat(result.bestDay().pnl()).isEqualTo("0.00");
	}

	@Test
	void theBalanceCanFallBelowZero() {
		Statistics result = of("100", "-150", "20");
		assertThat(result.endBalance()).isEqualTo("-30.00");
		assertThat(result.maxDrawdown().amount()).isEqualTo("150.00");
		assertThat(result.maxDrawdown().percent()).isEqualTo("150.00");
	}

	@Test
	void aPeakThatIsNotAboveZeroHasNoPercentage() {
		Statistics result = of("0", "-10");
		assertThat(result.maxDrawdown().amount()).isEqualTo("10.00");
		assertThat(result.maxDrawdown().percent()).isNull();
	}

	/** 100 → 90 is 10 %, 1000 → 950 is 5 %, but more money. */
	@Test
	void theDeepestDrawdownIsMeasuredInMoney() {
		Statistics result = of("100", "-10", "910", "-50");
		assertThat(result.maxDrawdown().amount()).isEqualTo("50.00");
		assertThat(result.maxDrawdown().percent()).isEqualTo("5.00");
	}

	@Test
	void ofEqualDrawdownsTheFirstCounts() {
		Statistics result = of("100", "-10", "110", "-10");
		assertThat(result.maxDrawdown().percent()).isEqualTo("10.00");
	}

	@Test
	void roundsHalfUp() {
		// 2 of 3 is 66.666...
		assertThat(of("1", "1", "1", "-1").winRate()).isEqualTo("66.67");
		assertThat(of("1", "1", "-1", "-1").winRate()).isEqualTo("33.33");
		assertThat(of("1", "1.125", "-1").profitFactor()).isEqualTo("1.13");
		assertThat(of("1", "-0.00001", "-0.00002").avgLoss()).isEqualTo("-0.00002");
	}

	@Test
	void addsUpDays() {
		List<ClosedTrade> trades = List.of(trade("2026-01-05", "10"), trade("2026-01-05", "-30"),
				trade("2026-01-06", "15"), trade("2026-01-07", "15"), trade("2026-01-08", "-20"));
		Statistics result = Statistics.of(BigDecimal.ZERO, trades);
		assertThat(result.bestDay().date()).isEqualTo("2026-01-06");
		assertThat(result.bestDay().pnl()).isEqualTo("15.00");
		assertThat(result.worstDay().date()).isEqualTo("2026-01-05");
		assertThat(result.worstDay().pnl()).isEqualTo("-20.00");
	}

	@Test
	void theBestDayCanBeALoss() {
		Statistics result = Statistics.of(BigDecimal.ZERO, List.of(trade("2026-01-05", "-5"), trade("2026-01-06", "-9")));
		assertThat(result.bestDay().pnl()).isEqualTo("-5.00");
		assertThat(result.worstDay().pnl()).isEqualTo("-9.00");
	}

	@Test
	void shortCurvesKeepEveryPoint() {
		List<EquityCurve.Point> points = EquityCurve.of(new BigDecimal("1000"),
				List.of(trade("2026-01-05", "50"), trade("2026-01-06", "-40.5")));
		assertThat(points).extracting(EquityCurve.Point::equity)
			.containsExactly(new BigDecimal("1050.00"), new BigDecimal("1009.50"));
		assertThat(EquityCurve.of(BigDecimal.ZERO, List.of())).isEmpty();
	}

	@Test
	void longCurvesKeepTheirShape() {
		for (int size : new int[] { 1000, 1001, 1002, 1500, 20_000 }) {
			Random random = new Random(size);
			List<ClosedTrade> trades = new ArrayList<>();
			for (int i = 0; i < size; i++) {
				trades.add(new ClosedTrade(Instant.ofEpochSecond(i), LocalDate.of(2026, 1, 5),
						BigDecimal.valueOf(random.nextInt(-500, 501), 2)));
			}
			List<BigDecimal> all = new ArrayList<>();
			BigDecimal equity = new BigDecimal("1000.00");
			for (ClosedTrade trade : trades) {
				equity = equity.add(trade.pnl());
				all.add(equity);
			}
			List<EquityCurve.Point> points = EquityCurve.of(new BigDecimal("1000"), trades);

			assertThat(points).hasSizeLessThanOrEqualTo(1000).hasSizeGreaterThan(400);
			assertThat(points).extracting(EquityCurve.Point::time).isSorted().doesNotHaveDuplicates();
			assertThat(points).allSatisfy((point) -> assertThat(point.equity())
				.isEqualByComparingTo(all.get((int) point.time().getEpochSecond())));
			assertThat(points.getFirst().time()).isEqualTo(Instant.ofEpochSecond(0));
			assertThat(points.getLast().time()).isEqualTo(Instant.ofEpochSecond(size - 1));
			assertThat(points.stream().map(EquityCurve.Point::equity).max(BigDecimal::compareTo).get())
				.isEqualByComparingTo(all.stream().max(BigDecimal::compareTo).get());
			assertThat(points.stream().map(EquityCurve.Point::equity).min(BigDecimal::compareTo).get())
				.isEqualByComparingTo(all.stream().min(BigDecimal::compareTo).get());
		}
	}

	private static Statistics of(String start, String... pnls) {
		List<ClosedTrade> trades = new ArrayList<>();
		for (String pnl : pnls) {
			trades.add(trade("2026-01-05", pnl));
		}
		return Statistics.of(new BigDecimal(start), trades);
	}

	private static ClosedTrade trade(String day, String pnl) {
		return new ClosedTrade(Instant.parse(day + "T12:00:00Z"), LocalDate.parse(day), new BigDecimal(pnl));
	}

}
