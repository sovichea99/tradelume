package com.tradelume.risk;

import java.math.BigDecimal;
import java.util.List;

import com.tradelume.risk.LotSizeCalculator.LotSize;

record LotSizeResponse(BigDecimal lot, BigDecimal riskAmount, BigDecimal actualRisk, List<LotSizeWarning> warnings) {

	static LotSizeResponse of(LotSize size) {
		return new LotSizeResponse(size.lot(), size.riskAmount(), size.actualRisk(), size.warnings());
	}

}
