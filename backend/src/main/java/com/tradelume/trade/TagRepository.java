package com.tradelume.trade;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Has no unscoped finder, so a tag can only be loaded for its owner. */
interface TagRepository extends Repository<Tag, UUID> {

	Tag saveAndFlush(Tag tag);

	Optional<Tag> findByIdAndUserId(UUID id, UUID userId);

	long countByUserId(UUID userId);

	void delete(Tag tag);

}
