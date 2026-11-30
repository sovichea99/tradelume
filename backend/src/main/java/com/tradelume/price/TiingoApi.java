package com.tradelume.price;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

/** The REST API of Tiingo, as far as it is used. */
interface TiingoApi {

	/** The date is ISO text, because a date object would be written in the format of the server's language. */
	@GetExchange("/tiingo/fx/xauusd/prices")
	List<Row> prices(@RequestParam String startDate, @RequestParam String resampleFreq);

	record Row(@Nullable OffsetDateTime date, @Nullable BigDecimal open, @Nullable BigDecimal high,
			@Nullable BigDecimal low, @Nullable BigDecimal close) {
	}

}
