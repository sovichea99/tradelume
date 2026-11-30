package com.tradelume.account;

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
@RequestMapping(path = "/accounts", version = "1")
class AccountController {

	private final AccountService accounts;

	AccountController(AccountService accounts) {
		this.accounts = accounts;
	}

	@GetMapping
	List<AccountResponse> list(@CurrentUserId UUID userId) {
		return this.accounts.listActive(userId).stream().map(AccountResponse::of).toList();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	AccountResponse create(@CurrentUserId UUID userId, @Valid @RequestBody CreateAccountRequest request) {
		return AccountResponse.of(this.accounts.create(userId, request));
	}

	@PutMapping("/{id}")
	AccountResponse update(@CurrentUserId UUID userId, @PathVariable UUID id,
			@Valid @RequestBody UpdateAccountRequest request) {
		return AccountResponse.of(this.accounts.update(userId, id, request));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void archive(@CurrentUserId UUID userId, @PathVariable UUID id) {
		this.accounts.archive(userId, id);
	}

}
