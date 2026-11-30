package com.tradelume.price;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class TimeframeTests {

	@ParameterizedTest
	@CsvSource({ "1m, 2026-11-30T17:59:59.999999Z, 2026-11-30T17:59:00Z", "1m, 2026-11-30T18:00:00Z, 2026-11-30T18:00:00Z",
			"5m, 2026-11-30T17:59:59Z, 2026-11-30T17:55:00Z", "15m, 2026-11-30T17:59:59Z, 2026-11-30T17:45:00Z",
			"1h, 2026-11-30T17:59:59Z, 2026-11-30T17:00:00Z", "4h, 2026-11-30T17:59:59Z, 2026-11-30T16:00:00Z",
			"4h, 2026-11-30T03:59:59Z, 2026-11-30T00:00:00Z", "1d, 2026-11-30T23:59:59Z, 2026-11-30T00:00:00Z",
			"1d, 2026-12-01T00:00:00Z, 2026-12-01T00:00:00Z", "1d, 2028-02-29T12:00:00Z, 2028-02-29T00:00:00Z" })
	void findsTheStartInUtc(String code, Instant moment, Instant start) {
		assertThat(Timeframe.of(code).orElseThrow().start(moment)).isEqualTo(start);
	}

	@Test
	void unknownCodesAreEmpty() {
		assertThat(Timeframe.of("2m")).isEmpty();
	}

}
