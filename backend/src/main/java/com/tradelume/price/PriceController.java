package com.tradelume.price;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/price", version = "1")
class PriceController {

	private final PriceFeedService feed;

	PriceController(PriceFeedService feed) {
		this.feed = feed;
	}

	@GetMapping("/latest")
	PriceUpdate latest() {
		return this.feed.latest();
	}

}
