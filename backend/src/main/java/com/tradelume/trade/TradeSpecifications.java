package com.tradelume.trade;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

final class TradeSpecifications {

	private TradeSpecifications() {
	}

	static Specification<Trade> visible(UUID userId, Collection<UUID> accountIds, TradeFilter filter, ZoneId timezone,
			LocalTime cutoff) {
		return (root, query, builder) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(builder.equal(root.get("userId"), userId));
			predicates.add(root.get("accountId").in(accountIds));
			predicates.add(builder.isNull(root.get("deletedAt")));
			if (filter.status() != null) {
				predicates.add((filter.status() == TradeStatus.OPEN) ? builder.isNull(root.get("closedAt"))
						: builder.isNotNull(root.get("closedAt")));
			}
			if (filter.side() != null) {
				predicates.add(builder.equal(root.get("side"), filter.side()));
			}
			if (filter.from() != null) {
				Instant start = TradingDateCalculator.start(filter.from(), timezone, cutoff);
				predicates.add(either(root, builder,
						builder.greaterThanOrEqualTo(root.<LocalDate>get("tradingDate"), filter.from()),
						builder.greaterThanOrEqualTo(root.<Instant>get("openedAt"), start)));
			}
			if (filter.to() != null) {
				Instant end = TradingDateCalculator.start(filter.to().plusDays(1), timezone, cutoff);
				predicates.add(either(root, builder,
						builder.lessThanOrEqualTo(root.<LocalDate>get("tradingDate"), filter.to()),
						builder.lessThan(root.<Instant>get("openedAt"), end)));
			}
			if (filter.tagId() != null) {
				Subquery<UUID> tagged = query.subquery(UUID.class);
				Root<TradeTag> tag = tagged.from(TradeTag.class);
				tagged.select(tag.get("tradeId"))
					.where(builder.equal(tag.get("tagId"), filter.tagId()), builder.equal(tag.get("userId"), userId));
				predicates.add(root.get("id").in(tagged));
			}
			return builder.and(predicates.toArray(Predicate[]::new));
		};
	}

	private static Predicate either(Root<Trade> root, CriteriaBuilder builder, Predicate closed, Predicate open) {
		return builder.or(closed, builder.and(builder.isNull(root.get("closedAt")), open));
	}

}
