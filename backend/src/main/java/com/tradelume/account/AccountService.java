package com.tradelume.account;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.tradelume.billing.PlanLimitService;
import com.tradelume.common.error.ApiException;
import com.tradelume.user.User;
import com.tradelume.user.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

	private static final String UNIQUE_DEMO_INDEX = "ux_accounts_active_demo";

	private final AccountRepository accounts;

	private final UserService users;

	private final PlanLimitService planLimits;

	private final Clock clock;

	AccountService(AccountRepository accounts, UserService users, PlanLimitService planLimits, Clock clock) {
		this.accounts = accounts;
		this.users = users;
		this.planLimits = planLimits;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<Account> listActive(UUID userId) {
		return this.accounts.findByUserIdAndArchivedAtIsNullOrderByCreatedAtAscIdAsc(userId);
	}

	/** Not found also means archived, or owned by another user. */
	@Transactional(readOnly = true)
	public Account getActive(UUID userId, UUID id) {
		return this.accounts.findByIdAndUserIdAndArchivedAtIsNull(id, userId)
			.orElseThrow(() -> ApiException.notFound("Account not found."));
	}

	/** Also finds an archived account, for reading its history. */
	@Transactional(readOnly = true)
	public Account get(UUID userId, UUID id) {
		return this.accounts.findByIdAndUserId(id, userId)
			.orElseThrow(() -> ApiException.notFound("Account not found."));
	}

	/**
	 * Like {@link #get}, and locks the account until the end of the transaction. Everything that changes
	 * trades of an account does this first, so that the totals of a day are never based on old data.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Account getAndLock(UUID userId, UUID id) {
		return this.accounts.findAndLock(id, userId)
			.orElseThrow(() -> ApiException.notFound("Account not found."));
	}

	/** Locks all accounts of the user, also archived ones, until the end of the transaction. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void lockAll(UUID userId) {
		this.accounts.findAllAndLock(userId);
	}

	@Transactional(readOnly = true)
	public long countActivePersonal(UUID userId) {
		return this.accounts.countByUserIdAndTypeAndArchivedAtIsNull(userId, AccountType.PERSONAL);
	}

	/** Includes archived accounts. */
	@Transactional(readOnly = true)
	public List<Account> personal(UUID userId) {
		return this.accounts.findByUserIdAndType(userId, AccountType.PERSONAL);
	}

	/** Includes archived accounts. */
	@Transactional(readOnly = true)
	public List<UUID> personalIds(UUID userId) {
		return this.accounts.findIds(userId, AccountType.PERSONAL);
	}

	@Transactional
	Account create(UUID userId, CreateAccountRequest request) {
		User user = this.users.getAndLock(userId);
		if (request.type() == AccountType.DEMO) {
			DemoRules.check(request);
		}
		else if (request.leverage() != null) {
			throw ApiException.invalid("leverage", "must be empty for a personal account");
		}
		if (request.type() == AccountType.PERSONAL) {
			this.planLimits.checkPersonalAccounts(user.getPlan(), countActivePersonal(userId));
		}
		Instant now = this.clock.instant();
		Account account = new Account(userId, request.type(), request.currency(), request.leverage(), now);
		account.update(request.name(), request.broker(), request.startBalance(), now);
		try {
			return this.accounts.saveAndFlush(account);
		}
		catch (DataIntegrityViolationException ex) {
			if (String.valueOf(ex.getMessage()).contains(UNIQUE_DEMO_INDEX)) {
				throw ApiException.conflict("You already have a demo account in this currency. Archive it to start again.");
			}
			throw ex;
		}
	}

	@Transactional
	Account update(UUID userId, UUID id, UpdateAccountRequest request) {
		Account account = getActive(userId, id);
		Instant now = this.clock.instant();
		if (account.getType() == AccountType.DEMO) {
			if (request.broker() != null) {
				throw ApiException.invalid("broker", "must be empty for a demo account");
			}
			if (request.startBalance() != null) {
				throw ApiException.invalid("startBalance", "must not be changed for a demo account");
			}
			account.update(request.name(), null, account.getStartBalance(), now);
		}
		else {
			if (request.startBalance() == null) {
				throw ApiException.invalid("startBalance", "must not be null");
			}
			account.update(request.name(), request.broker(), request.startBalance(), now);
		}
		return account;
	}

	@Transactional
	void archive(UUID userId, UUID id) {
		getActive(userId, id).archive(this.clock.instant());
	}

}
