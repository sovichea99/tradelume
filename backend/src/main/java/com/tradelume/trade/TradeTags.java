package com.tradelume.trade;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.tradelume.common.error.ApiException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Which tags a trade has. */
@Component
class TradeTags {

	private final JdbcClient jdbc;

	TradeTags(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** The caller holds the lock of the trade. */
	@Transactional(propagation = Propagation.MANDATORY)
	void replace(UUID userId, UUID tradeId, Set<UUID> tagIds) {
		if (!tagIds.isEmpty()) {
			// Locked, so that a tag cannot be deleted between this check and the insert.
			List<UUID> own = this.jdbc.sql("SELECT id FROM tags WHERE user_id = :user AND id IN (:ids) ORDER BY id FOR KEY SHARE")
				.param("user", userId)
				.param("ids", tagIds)
				.query(UUID.class)
				.list();
			if (own.size() != tagIds.size()) {
				throw ApiException.invalid("tagIds", "must be your own tags");
			}
		}
		this.jdbc.sql("DELETE FROM trade_tags WHERE trade_id = ? AND user_id = ?").params(tradeId, userId).update();
		for (UUID tagId : tagIds) {
			this.jdbc.sql("INSERT INTO trade_tags (trade_id, tag_id, user_id) VALUES (?, ?, ?)")
				.params(tradeId, tagId, userId)
				.update();
		}
	}

	/** Trades without tags are left out. */
	@Transactional(readOnly = true)
	Map<UUID, List<TagRef>> of(UUID userId, Collection<UUID> tradeIds) {
		Map<UUID, List<TagRef>> result = new HashMap<>();
		if (!tradeIds.isEmpty()) {
			this.jdbc.sql("""
					SELECT tt.trade_id, g.id, g.type, g.name FROM trade_tags tt
					JOIN tags g ON g.id = tt.tag_id AND g.user_id = tt.user_id
					WHERE tt.user_id = :user AND tt.trade_id IN (:ids)
					ORDER BY g.type DESC, lower(g.name), g.id
					""").param("user", userId).param("ids", tradeIds).query((row) -> {
				result.computeIfAbsent(row.getObject("trade_id", UUID.class), (id) -> new ArrayList<>())
					.add(new TagRef(row.getObject("id", UUID.class), TagType.valueOf(row.getString("type")),
							row.getString("name")));
			});
		}
		return result;
	}

	record TagRef(UUID id, TagType type, String name) {
	}

}
