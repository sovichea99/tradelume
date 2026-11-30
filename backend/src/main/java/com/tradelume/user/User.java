package com.tradelume.user;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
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
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String email;

	private String passwordHash;

	private String displayName;

	@Enumerated(EnumType.STRING)
	private Plan plan = Plan.FREE;

	private String timezone = "UTC";

	// Without this, Hibernate shifts the time from the server's timezone to hibernate.jdbc.time_zone.
	@JdbcTypeCode(SqlTypes.LOCAL_TIME)
	private LocalTime dayCutoff = LocalTime.MIDNIGHT;

	@Column(precision = 18, scale = 5)
	private BigDecimal dailyLossLimit;

	private Integer maxTradesPerDay;

	private Instant createdAt;

	private Instant updatedAt;

	protected User() {
	}

	User(String email, String passwordHash, String displayName, Instant now) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.displayName = displayName;
		this.createdAt = now;
		this.updatedAt = now;
	}

	void updateSettings(String displayName, String timezone, LocalTime dayCutoff, BigDecimal dailyLossLimit,
			Integer maxTradesPerDay, Instant now) {
		this.displayName = displayName;
		this.timezone = timezone;
		this.dayCutoff = dayCutoff;
		this.dailyLossLimit = dailyLossLimit;
		this.maxTradesPerDay = maxTradesPerDay;
		this.updatedAt = now;
	}

	public UUID getId() {
		return this.id;
	}

	public String getEmail() {
		return this.email;
	}

	public String getPasswordHash() {
		return this.passwordHash;
	}

	public String getDisplayName() {
		return this.displayName;
	}

	public Plan getPlan() {
		return this.plan;
	}

	public String getTimezone() {
		return this.timezone;
	}

	public LocalTime getDayCutoff() {
		return this.dayCutoff;
	}

	public BigDecimal getDailyLossLimit() {
		return this.dailyLossLimit;
	}

	public Integer getMaxTradesPerDay() {
		return this.maxTradesPerDay;
	}

}
