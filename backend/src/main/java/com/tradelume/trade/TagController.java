package com.tradelume.trade;

import java.util.List;
import java.util.UUID;

import com.tradelume.common.security.CurrentUserId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/tags", version = "1")
class TagController {

	private final TagService tags;

	TagController(TagService tags) {
		this.tags = tags;
	}

	@GetMapping
	List<TagResponse> list(@CurrentUserId UUID userId) {
		return this.tags.list(userId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	TagResponse create(@CurrentUserId UUID userId, @Valid @RequestBody TagRequests.Create request) {
		return this.tags.create(userId, request);
	}

	@PutMapping("/{id}")
	TagResponse rename(@CurrentUserId UUID userId, @PathVariable UUID id,
			@Valid @RequestBody TagRequests.Rename request) {
		return this.tags.rename(userId, id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUserId UUID userId, @PathVariable UUID id) {
		this.tags.delete(userId, id);
	}

}
