package com.tradelume.trade;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.tradelume.common.PageResponse;
import com.tradelume.common.security.CurrentUserId;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/trades", version = "1")
class TradeController {

	private final TradeService trades;

	private final ScreenshotService screenshots;

	private final TradeTags tags;

	TradeController(TradeService trades, ScreenshotService screenshots, TradeTags tags) {
		this.tags = tags;
		this.trades = trades;
		this.screenshots = screenshots;
	}

	@GetMapping
	PageResponse<TradeResponse> list(@CurrentUserId UUID userId, @RequestParam(required = false) UUID accountId,
			@RequestParam(required = false) TradeStatus status, @RequestParam(required = false) TradeSide side,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
			@RequestParam(required = false) UUID tagId, @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		TradeFilter filter = new TradeFilter(accountId, status, side, from, to, tagId);
		Page<Trade> trades = this.trades.list(userId, filter, page, size);
		Map<UUID, List<TradeTags.TagRef>> byTrade = this.tags.of(userId, trades.map(Trade::getId).getContent());
		return PageResponse.of(trades,
				(trade) -> TradeResponse.of(trade, byTrade.getOrDefault(trade.getId(), List.of())));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	TradeResponse create(@CurrentUserId UUID userId, @Validated(TradeRequest.Create.class) @RequestBody TradeRequest request) {
		return respond(userId, this.trades.create(userId, request));
	}

	@GetMapping("/{id}")
	TradeResponse get(@CurrentUserId UUID userId, @PathVariable UUID id) {
		return respond(userId, this.trades.get(userId, id));
	}

	@PutMapping("/{id}")
	TradeResponse update(@CurrentUserId UUID userId, @PathVariable UUID id,
			@Validated(TradeRequest.Update.class) @RequestBody TradeRequest request) {
		return respond(userId, this.trades.update(userId, id, request));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUserId UUID userId, @PathVariable UUID id) {
		this.trades.delete(userId, id).ifPresent(this.screenshots::discard);
	}

	private TradeResponse respond(UUID userId, Trade trade) {
		return TradeResponse.of(trade,
				this.tags.of(userId, List.of(trade.getId())).getOrDefault(trade.getId(), List.of()));
	}

}
