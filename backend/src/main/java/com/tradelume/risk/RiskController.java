package com.tradelume.risk;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/risk", version = "1")
class RiskController {

	/** Stores nothing and reads no user data, so it needs no user id. */
	@PostMapping("/lot-size")
	LotSizeResponse lotSize(@Valid @RequestBody LotSizeRequest request) {
		return LotSizeResponse.of(LotSizeCalculator.calculate(request.accountBalance(), request.riskPercent(),
				request.entryPrice(), request.stopLoss()));
	}

}
