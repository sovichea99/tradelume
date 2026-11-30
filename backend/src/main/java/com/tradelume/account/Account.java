package com.tradelume.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "accounts")
public class Account {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(updatable = false)
	private UUID userId;

	private String name;

	private String broker;

	@Enumerated(EnumType.STRING)
	@Column(updatable = false)
	private AccountType type;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Enumerated(EnumType.STRING)
	@Column(length = 3, updatable = false)
	private AccountCurrency currency;

	@Column(precision = 18, scale = 5)
	private BigDecimal startBalance;

	@Column(updatable = false)
	private Integer leverage;

	private Instant archivedAt;

	private Instant createdAt;

	private Instant updatedAt;

	protected Account() {
	}

	Account(UUID userId, AccountType type, AccountCurrency currency, Integer leverage, Instant now) {
		this.userId = userId;
		this.type = type;
		this.currency = currency;
		this.leverage = leverage;
		this.createdAt = now;
	}

	void update(String name, String broker, BigDecimal startBalance, Instant now) {
		this.name = name;
		this.broker = broker;
		this.startBalance = startBalance;
		this.updatedAt = now;
	}

	void archive(Instant now) {
		this.archivedAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return this.id;
	}

	public String getName() {
		return this.name;
	}

	public String getBroker() {
		return this.broker;
	}

	public AccountType getType() {
		return this.type;
	}

	public AccountCurrency getCurrency() {
		return this.currency;
	}

	public BigDecimal getStartBalance() {
		return this.startBalance;
	}

	public boolean isArchived() {
		return this.archivedAt != null;
	}

	public Integer getLeverage() {
		return this.leverage;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

}
