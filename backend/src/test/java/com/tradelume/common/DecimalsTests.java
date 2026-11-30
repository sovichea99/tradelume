package com.tradelume.common;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class DecimalsTests {

	@ParameterizedTest
	@CsvSource({ "10000.00000,10000.00", "0.00000,0.00", "-0.50000,-0.50", "1.23450,1.2345", "1E+3,1000.00" })
	void keepsAtLeastTwoDecimalsWithoutRounding(BigDecimal value, String expected) {
		assertThat(Decimals.trim(value).toPlainString()).isEqualTo(expected);
	}

	@Test
	void keepsNull() {
		assertThat(Decimals.trim(null)).isNull();
	}

}
