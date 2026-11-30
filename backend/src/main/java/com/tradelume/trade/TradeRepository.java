package com.tradelume.trade;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/** The specification must come from {@link TradeSpecifications}, which always filters by user. */
interface TradeRepository extends Repository<Trade, UUID>, JpaSpecificationExecutor<Trade> {

	Trade saveAndFlush(Trade trade);

	Optional<Trade> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

}
