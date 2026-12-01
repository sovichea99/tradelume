package com.tradelume.trade;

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

@Entity
@Table(name = "tags")
class Tag {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(updatable = false)
	private TagType type;

	private String name;

	private Instant createdAt;

	private Instant updatedAt;

	protected Tag() {
	}

	Tag(UUID userId, TagType type, String name, Instant now) {
		this.userId = userId;
		this.type = type;
		this.name = name;
		this.createdAt = now;
		this.updatedAt = now;
	}

	void rename(String name, Instant now) {
		this.name = name;
		this.updatedAt = now;
	}

	UUID getId() {
		return this.id;
	}

	TagType getType() {
		return this.type;
	}

	String getName() {
		return this.name;
	}

}
