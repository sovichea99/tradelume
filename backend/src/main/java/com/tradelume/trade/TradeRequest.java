package com.tradelume.trade;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;

/**
 * The fields a user types. The account is only used when creating a trade, the version only when editing
 * one. The limits keep every result inside its column.
 */
record TradeRequest(@NotNull(groups = TradeRequest.Create.class) UUID accountId,
		@NotNull(groups = TradeRequest.Update.class) Long version, @NotNull TradeSide side,
		@NotNull @DecimalMin("0.01") @DecimalMax("1000") @Digits(integer = 4, fraction = 2) BigDecimal lot,
		@NotNull @Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal entryPrice,
		@Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal exitPrice,
		@Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal stopLoss,
		@Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal takeProfit,
		@DecimalMin("-1000000") @DecimalMax("1000000") @Digits(integer = 7, fraction = 5) BigDecimal fees,
		@NotNull Instant openedAt, Instant closedAt,
		@Size(max = 5000) @Pattern(regexp = "[^\\x00]*", message = "must not contain null characters") String notes,
		@Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*",
				message = "must not contain control characters") String emotion,
		@Min(1) @Max(5) Integer rating, @Size(max = 10) Set<@NotNull UUID> tagIds) {

	interface Create extends Default {

	}

	interface Update extends Default {

	}

	TradeRequest {
		tagIds = (tagIds != null) ? tagIds : Set.of();
		fees = (fees != null) ? fees : BigDecimal.ZERO;
		// The precision of the database, so that what is checked is what is stored.
		openedAt = (openedAt != null) ? openedAt.truncatedTo(ChronoUnit.MICROS) : null;
		closedAt = (closedAt != null) ? closedAt.truncatedTo(ChronoUnit.MICROS) : null;
		notes = (notes == null || notes.isBlank()) ? null : notes.strip();
		emotion = (emotion == null || emotion.isBlank()) ? null : emotion.strip();
	}

	boolean isClosed() {
		return this.exitPrice != null;
	}

}
