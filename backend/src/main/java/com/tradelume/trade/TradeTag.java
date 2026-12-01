package com.tradelume.trade;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Only for queries. Written by {@link TradeTags}. */
@Entity
@Table(name = "trade_tags")
@IdClass(TradeTag.Key.class)
class TradeTag {

	@Id
	private UUID tradeId;

	@Id
	private UUID tagId;

	private UUID userId;

	protected TradeTag() {
	}

	record Key(UUID tradeId, UUID tagId) implements Serializable {
	}

}
