package com.tradelume.trade;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import com.tradelume.common.error.ApiException;
import com.tradelume.user.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TagService {

	private static final int MAX_TAGS = 100;

	private static final String UNIQUE_NAME_INDEX = "ux_tags_user_type_name";

	private final TagRepository tags;

	private final UserService users;

	private final JdbcClient jdbc;

	private final Clock clock;

	TagService(TagRepository tags, UserService users, JdbcClient jdbc, Clock clock) {
		this.tags = tags;
		this.users = users;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	List<TagResponse> list(UUID userId) {
		return this.jdbc.sql("""
				SELECT g.id, g.type, g.name, count(t.id) AS trade_count
				FROM tags g
				LEFT JOIN trade_tags tt ON tt.tag_id = g.id AND tt.user_id = g.user_id
				LEFT JOIN trades t ON t.id = tt.trade_id AND t.user_id = g.user_id AND t.deleted_at IS NULL
				WHERE g.user_id = ?
				GROUP BY g.id ORDER BY g.type DESC, lower(g.name), g.id
				""")
			.param(userId)
			.query((row, index) -> new TagResponse(row.getObject("id", UUID.class),
					TagType.valueOf(row.getString("type")), row.getString("name"), row.getLong("trade_count")))
			.list();
	}

	@Transactional
	TagResponse create(UUID userId, TagRequests.Create request) {
		// The lock lets nobody pass the limit with two requests at once.
		this.users.getAndLock(userId);
		if (this.tags.countByUserId(userId) >= MAX_TAGS) {
			throw ApiException.conflict("You can have at most " + MAX_TAGS + " tags.");
		}
		Tag tag = save(new Tag(userId, request.type(), request.name(), this.clock.instant()));
		return new TagResponse(tag.getId(), tag.getType(), tag.getName(), 0);
	}

	@Transactional
	TagResponse rename(UUID userId, UUID id, TagRequests.Rename request) {
		Tag tag = get(userId, id);
		tag.rename(request.name(), this.clock.instant());
		save(tag);
		return list(userId).stream().filter((item) -> item.id().equals(id)).findFirst().orElseThrow();
	}

	/** The database removes the tag from all trades. */
	@Transactional
	void delete(UUID userId, UUID id) {
		this.tags.delete(get(userId, id));
	}

	private Tag get(UUID userId, UUID id) {
		return this.tags.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Tag not found."));
	}

	private Tag save(Tag tag) {
		try {
			return this.tags.saveAndFlush(tag);
		}
		catch (DataIntegrityViolationException ex) {
			if (String.valueOf(ex.getMessage()).contains(UNIQUE_NAME_INDEX)) {
				throw ApiException.conflict("You already have a tag with this name.");
			}
			throw ex;
		}
	}

}
