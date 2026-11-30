package com.tradelume.trade;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class PnlCalculatorTests {

	@ParameterizedTest(name = "{0}")
	@CsvSource({
			// name, side, lot, entry, exit, fees, net
			"example of the docs, BUY, 0.10, 2650.00, 2655.50, 0.70, 54.30000",
			"buy that loses, BUY, 0.10, 2655.50, 2650.00, 0.70, -55.70000",
			"sell that wins, SELL, 0.10, 2655.50, 2650.00, 0.70, 54.30000",
			"sell that loses, SELL, 0.10, 2650.00, 2655.50, 0.70, -55.70000",
			"no move, BUY, 1.00, 2650.00, 2650.00, 0, 0.00000",
			"no move with fees, SELL, 1.00, 2650.00, 2650.00, 7.00, -7.00000",
			"credit adds, BUY, 0.10, 2650.00, 2655.50, -1.25, 56.25000",
			"credit shrinks a loss, SELL, 0.10, 2650.00, 2655.50, -1.25, -53.75000",
			"credit turns a loss into a win, BUY, 0.01, 2650.00, 2649.00, -1.50, 0.50000",
			"fees turn a win into a loss, BUY, 0.01, 2650.00, 2650.50, 0.70, -0.20000",
			"one lot is 100 ounces, BUY, 1, 2650, 2651, 0, 100.00000",
			"smallest lot, BUY, 0.01, 2650.00, 2650.01, 0, 0.01000",
			"decimals that floating point cannot hold, BUY, 0.30, 0.10, 0.30, 0, 6.00000" })
	void calculates(String name, TradeSide side, BigDecimal lot, BigDecimal entry, BigDecimal exit, BigDecimal fees,
			BigDecimal net) {
		// isEqualTo also compares the scale
		assertThat(PnlCalculator.netPnl(side, lot, entry, exit, fees)).isEqualTo(net);
	}

	@ParameterizedTest
	@CsvSource({
			// 0.0001 lot: the gross is a hundredth of the move
			"0.00049, 0, 0.00000", "0.00050, 0, 0.00001", "0.00051, 0, 0.00001", "-0.00049, 0, 0.00000",
			"-0.00050, 0, -0.00001", "0.12345, 0, 0.00123",
			// -0.000005 in total. Rounding the gross first would give 0.
			"0.00050, 0.00001, -0.00001" })
	void roundsHalfUpOnceAtTheEnd(BigDecimal move, BigDecimal fees, BigDecimal net) {
		BigDecimal entry = new BigDecimal("2650.00000");
		assertThat(PnlCalculator.netPnl(TradeSide.BUY, new BigDecimal("0.0001"), entry, entry.add(move), fees))
			.isEqualTo(net);
	}

	@Test
	void buyAndSellAreOpposite() {
		for (int cents = -5000; cents <= 5000; cents += 37) {
			BigDecimal entry = new BigDecimal("2650.00");
			BigDecimal exit = entry.add(BigDecimal.valueOf(cents, 2));
			BigDecimal lot = new BigDecimal("0.37");
			assertThat(PnlCalculator.netPnl(TradeSide.BUY, lot, entry, exit, BigDecimal.ZERO))
				.isEqualTo(PnlCalculator.netPnl(TradeSide.SELL, lot, entry, exit, BigDecimal.ZERO).negate());
		}
	}

	@Test
	void aCentLotMakesTheSameNumberOfCentsAsALotMakesDollars() {
		BigDecimal entry = new BigDecimal("2650.00");
		BigDecimal exit = new BigDecimal("2655.50");
		BigDecimal cents = PnlCalculator.netPnl(TradeSide.BUY, new BigDecimal("0.10"), entry, exit, BigDecimal.ZERO);
		// 0.10 cent lot is 0.0010 lot
		BigDecimal dollars = PnlCalculator.netPnl(TradeSide.BUY, new BigDecimal("0.0010"), entry, exit, BigDecimal.ZERO);

		assertThat(cents).isEqualByComparingTo("55.00");
		assertThat(dollars.movePointRight(2)).isEqualByComparingTo(cents);
	}

	@Test
	void keepsEveryDigitOfLargeValues() {
		assertThat(PnlCalculator.netPnl(TradeSide.BUY, new BigDecimal("999999.9999"), new BigDecimal("0.00001"),
				new BigDecimal("9999999999999.99999"), new BigDecimal("0.00001")))
			.isEqualTo(new BigDecimal("999999999899999997999.99999"));
	}

	@ParameterizedTest
	@EnumSource(TradeSide.class)
	void needsAClosedTrade(TradeSide side) {
		assertThatNullPointerException().isThrownBy(
				() -> PnlCalculator.netPnl(side, BigDecimal.ONE, BigDecimal.ONE, null, BigDecimal.ZERO));
	}

}
