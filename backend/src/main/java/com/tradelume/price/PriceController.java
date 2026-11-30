package com.tradelume.price;

import java.util.List;

import com.tradelume.common.error.ApiException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/price", version = "1")
class PriceController {

	private final PriceFeedService feed;

	private final CandleService candles;

	PriceController(PriceFeedService feed, CandleService candles) {
		this.feed = feed;
		this.candles = candles;
	}

	@GetMapping("/latest")
	PriceUpdate latest() {
		return this.feed.latest();
	}

	@GetMapping("/candles")
	List<Candle> candles(@RequestParam String tf, @RequestParam(defaultValue = "500") @Min(1) @Max(1000) int limit) {
		Timeframe timeframe = Timeframe.of(tf)
			.orElseThrow(() -> ApiException.invalid("tf", "must be one of 1m, 5m, 15m, 1h, 4h, 1d"));
		return this.candles.latest(timeframe, limit);
	}

}
