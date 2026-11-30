package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "trades")
public class Trade {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(updatable = false)
	private UUID userId;

	@Column(updatable = false)
	private UUID accountId;

	private String symbol = "XAUUSD";

	@Enumerated(EnumType.STRING)
	private TradeSide side;

	@Column(precision = 10, scale = 4)
	private BigDecimal lot;

	@Column(precision = 18, scale = 5)
	private BigDecimal entryPrice;

	@Column(precision = 18, scale = 5)
	private BigDecimal exitPrice;

	@Column(precision = 18, scale = 5)
	private BigDecimal stopLoss;

	@Column(precision = 18, scale = 5)
	private BigDecimal takeProfit;

	@Column(precision = 18, scale = 5)
	private BigDecimal fees;

	@Column(precision = 18, scale = 5)
	private BigDecimal pnl;

	private Instant openedAt;

	private Instant closedAt;

	private LocalDate tradingDate;

	private String notes;

	private String emotion;

	private Short rating;

	// Written only by TradeRepository.setScreenshotKey, so that saving a trade cannot bring back an old key.
	@Column(insertable = false, updatable = false)
	private String screenshotKey;

	@Version
	private long version;

	private Instant deletedAt;

	private Instant createdAt;

	private Instant updatedAt;

	protected Trade() {
	}

	Trade(UUID userId, UUID accountId, Instant now) {
		this.userId = userId;
		this.accountId = accountId;
		this.createdAt = now;
	}

	/** The results belong to a closed trade; both are null for an open one. */
	void update(TradeRequest input, BigDecimal pnl, LocalDate tradingDate, Instant now) {
		this.side = input.side();
		this.lot = input.lot();
		this.entryPrice = input.entryPrice();
		this.exitPrice = input.exitPrice();
		this.stopLoss = input.stopLoss();
		this.takeProfit = input.takeProfit();
		this.fees = input.fees();
		this.openedAt = input.openedAt();
		this.closedAt = input.closedAt();
		this.notes = input.notes();
		this.emotion = input.emotion();
		this.rating = (input.rating() != null) ? input.rating().shortValue() : null;
		this.pnl = pnl;
		this.tradingDate = tradingDate;
		this.updatedAt = now;
	}

	void delete(Instant now) {
		this.deletedAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return this.id;
	}

	public UUID getUserId() {
		return this.userId;
	}

	public UUID getAccountId() {
		return this.accountId;
	}

	public String getSymbol() {
		return this.symbol;
	}

	public TradeSide getSide() {
		return this.side;
	}

	public TradeStatus getStatus() {
		return (this.closedAt != null) ? TradeStatus.CLOSED : TradeStatus.OPEN;
	}

	public BigDecimal getLot() {
		return this.lot;
	}

	public BigDecimal getEntryPrice() {
		return this.entryPrice;
	}

	public BigDecimal getExitPrice() {
		return this.exitPrice;
	}

	public BigDecimal getStopLoss() {
		return this.stopLoss;
	}

	public BigDecimal getTakeProfit() {
		return this.takeProfit;
	}

	public BigDecimal getFees() {
		return this.fees;
	}

	public BigDecimal getPnl() {
		return this.pnl;
	}

	public Instant getOpenedAt() {
		return this.openedAt;
	}

	public Instant getClosedAt() {
		return this.closedAt;
	}

	public LocalDate getTradingDate() {
		return this.tradingDate;
	}

	public String getNotes() {
		return this.notes;
	}

	public String getEmotion() {
		return this.emotion;
	}

	public Short getRating() {
		return this.rating;
	}

	public String getScreenshotKey() {
		return this.screenshotKey;
	}

	public long getVersion() {
		return this.version;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

}
