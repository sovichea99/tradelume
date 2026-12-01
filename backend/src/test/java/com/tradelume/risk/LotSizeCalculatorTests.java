package com.tradelume.risk;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import com.tradelume.common.error.ApiException;
import com.tradelume.risk.LotSizeCalculator.LotSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class LotSizeCalculatorTests {

	@ParameterizedTest(name = "{0}")
	@CsvSource({
			// name, balance, risk %, entry, stop, lot, riskAmount, actualRisk, warnings (space separated)
			"example of the docs, 10000, 1, 2650.00, 2645.00, 0.20, 100.00, 100.00, ''",
			"rounds the lot down, 1000, 1, 2650.00, 2647.00, 0.03, 10.00, 9.00, ''",
			"stop above the entry, 1000, 1, 2650.00, 2653.00, 0.03, 10.00, 9.00, ''",
			"exactly 2 percent is not high, 1000, 2, 2650.00, 2645.00, 0.04, 20.00, 20.00, ''",
			"3 percent is high, 1000, 3, 2650.00, 2645.00, 0.06, 30.00, 30.00, HIGH_RISK",
			"below the smallest lot, 100, 1, 2650.00, 2645.00, 0.00, 1.00, 0.00, BELOW_MIN_LOT",
			"above the largest lot, 1000000000, 100, 2650.00, 2649.99, 1000.00, 1000000000.00, 1000.00, ABOVE_MAX_LOT HIGH_RISK" })
	void examplesOfTheContract(String name, BigDecimal balance, BigDecimal riskPercent, BigDecimal entry,
			BigDecimal stop, BigDecimal lot, BigDecimal riskAmount, BigDecimal actualRisk, String warnings) {
		// isEqualTo also compares the scale
		assertThat(LotSizeCalculator.calculate(balance, riskPercent, entry, stop))
			.isEqualTo(new LotSize(lot, riskAmount, actualRisk, warnings(warnings)));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({
			// 0.0666... would be 0.07 rounded half up, and lose 10.50
			"rounds down where half up would round up, 1000, 1, 2650.00, 2648.50, 0.06, 10.00, 9.00, ''",
			"0.0099... is not the smallest lot, 499.99, 1, 2650.00, 2645.00, 0.00, 5.00, 0.00, BELOW_MIN_LOT",
			"exactly the smallest lot, 500, 1, 2650.00, 2645.00, 0.01, 5.00, 5.00, ''",
			"exactly the largest lot, 100000, 100, 2650.00, 2649.00, 1000.00, 100000.00, 100000.00, HIGH_RISK",
			"just above the largest lot, 100001, 1, 2650.00, 2649.99, 1000.00, 1000.01, 1000.00, ABOVE_MAX_LOT",
			"just above 2 percent, 1000, 2.01, 2650.00, 2645.00, 0.04, 20.10, 20.00, HIGH_RISK",
			"too small and too risky, 10, 3, 2650.00, 2645.00, 0.00, 0.30, 0.00, BELOW_MIN_LOT HIGH_RISK",
			"amounts round half up, 1, 0.5, 2650.00, 2649.00, 0.00, 0.01, 0.00, BELOW_MIN_LOT",
			"cents of a cent account, 1000.555, 1, 2650.00, 2649.00, 0.10, 10.01, 10.00, ''",
			"stop with 5 decimals, 10000, 1, 2650.00000, 2649.99999, 1000.00, 100.00, 1.00, ABOVE_MAX_LOT" })
	void edges(String name, BigDecimal balance, BigDecimal riskPercent, BigDecimal entry, BigDecimal stop,
			BigDecimal lot, BigDecimal riskAmount, BigDecimal actualRisk, String warnings) {
		assertThat(LotSizeCalculator.calculate(balance, riskPercent, entry, stop))
			.isEqualTo(new LotSize(lot, riskAmount, actualRisk, warnings(warnings)));
	}

	@Test
	void neverRisksMoreThanAsked() {
		BigDecimal entry = new BigDecimal("2650.00");
		for (int cents = 1; cents <= 3000; cents += 7) {
			BigDecimal stop = entry.subtract(BigDecimal.valueOf(cents, 2));
			LotSize size = LotSizeCalculator.calculate(new BigDecimal("2345.67"), new BigDecimal("1.5"), entry, stop);
			assertThat(size.actualRisk()).isLessThanOrEqualTo(size.riskAmount());
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "2", "2.0", "2.00" })
	void twoPercentIsNotHighWhateverItsScale(BigDecimal riskPercent) {
		assertThat(LotSizeCalculator
			.calculate(new BigDecimal("1000"), riskPercent, new BigDecimal("2650.00"), new BigDecimal("2645.00"))
			.warnings()).isEmpty();
	}

	@Test
	void theLotComesFromTheExactRisk() {
		// 10.005 is shown as 10.01, which would buy 0.01 lot at a 10.01 stop and lose more than 10.005
		assertThat(LotSizeCalculator.calculate(new BigDecimal("1000.5"), BigDecimal.ONE, new BigDecimal("2650.00"),
				new BigDecimal("2639.99")))
			.isEqualTo(new LotSize(new BigDecimal("0.00"), new BigDecimal("10.01"), new BigDecimal("0.00"),
					List.of(LotSizeWarning.BELOW_MIN_LOT)));
	}

	@Test
	void takesTheLargestLotThatFitsTheRisk() {
		BigDecimal step = new BigDecimal("0.01");
		BigDecimal maxLot = new BigDecimal("1000.00");
		Random random = new Random(51);
		for (int i = 0; i < 20_000; i++) {
			BigDecimal balance = anyMagnitude(random, 14, 5);
			BigDecimal riskPercent = anyMagnitude(random, 4, 2);
			BigDecimal entry = BigDecimal.valueOf(random.nextLong(100_000, 1_000_000_000L), 5);
			BigDecimal distance = anyMagnitude(random, 8, 5);
			BigDecimal below = entry.subtract(distance);
			BigDecimal stop = (random.nextBoolean() && below.signum() > 0) ? below : entry.add(distance);
			String input = balance + " " + riskPercent + "% " + entry + " / " + stop;

			LotSize size = LotSizeCalculator.calculate(balance, riskPercent, entry, stop);

			BigDecimal risk = balance.multiply(riskPercent).movePointLeft(2);
			BigDecimal lossPerLot = entry.subtract(stop).abs().movePointRight(2);
			BigDecimal loss = size.lot().multiply(lossPerLot);
			assertThat(size.lot().scale()).as(input).isEqualTo(2);
			assertThat(loss).as(input).isLessThanOrEqualTo(risk);
			assertThat(size.riskAmount()).as(input).isEqualTo(risk.setScale(2, RoundingMode.HALF_UP));
			assertThat(size.actualRisk()).as(input).isEqualTo(loss.setScale(2, RoundingMode.HALF_UP));
			assertThat(size.actualRisk()).as(input).isLessThanOrEqualTo(size.riskAmount());
			if (size.warnings().contains(LotSizeWarning.ABOVE_MAX_LOT)) {
				assertThat(size.lot()).as(input).isEqualTo(maxLot);
				assertThat(maxLot.add(step).multiply(lossPerLot)).as(input).isLessThanOrEqualTo(risk);
			}
			else {
				assertThat(size.lot()).as(input).isLessThanOrEqualTo(maxLot);
				assertThat(size.lot().add(step).multiply(lossPerLot)).as(input).isGreaterThan(risk);
			}
			assertThat(size.warnings().contains(LotSizeWarning.BELOW_MIN_LOT)).as(input)
				.isEqualTo(size.lot().signum() == 0);
			assertThat(size.warnings().contains(LotSizeWarning.HIGH_RISK)).as(input)
				.isEqualTo(riskPercent.compareTo(BigDecimal.TWO) > 0);
			assertThat(size.warnings()).as(input).doesNotHaveDuplicates().isSortedAccordingTo(Comparator.naturalOrder());
		}
	}

	@Test
	void stopAtTheEntryIsInvalid() {
		assertThatExceptionOfType(ApiException.class)
			.isThrownBy(() -> LotSizeCalculator.calculate(new BigDecimal("1000"), BigDecimal.ONE,
					new BigDecimal("2650.00"), new BigDecimal("2650")))
			.satisfies((ex) -> assertThat(ex.getErrors()).singleElement()
				.satisfies((error) -> assertThat(error.field()).isEqualTo("stopLoss")));
	}

	/** Small values are as likely as large ones, so that the rounding of small amounts is reached. */
	private static BigDecimal anyMagnitude(Random random, int maxDigits, int scale) {
		long bound = BigDecimal.ONE.movePointRight(random.nextInt(1, maxDigits + 1)).longValueExact();
		return BigDecimal.valueOf(random.nextLong(1, bound), scale);
	}

	private static List<LotSizeWarning> warnings(String names) {
		return (names == null || names.isBlank()) ? List.of()
				: Arrays.stream(names.split(" ")).map(LotSizeWarning::valueOf).toList();
	}

}
