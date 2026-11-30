package com.tradelume.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Has no unscoped finder, so an account can only be loaded for its owner. */
interface AccountRepository extends Repository<Account, UUID> {

	Account saveAndFlush(Account account);

	List<Account> findByUserIdAndArchivedAtIsNullOrderByCreatedAtAscIdAsc(UUID userId);

	Optional<Account> findByIdAndUserId(UUID id, UUID userId);

	Optional<Account> findByIdAndUserIdAndArchivedAtIsNull(UUID id, UUID userId);

}
