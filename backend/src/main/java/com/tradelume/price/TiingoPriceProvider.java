package com.tradelume.price;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Real gold prices from Tiingo, see docs/PRICE_PROVIDERS.md. Nothing that Tiingo sends is written to disk. */
class TiingoPriceProvider implements PriceProvider {

	private static final Logger log = LoggerFactory.getLogger(TiingoPriceProvider.class);

	private static final String TICKER = "xauusd";

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

	private static final Duration READ_TIMEOUT = Duration.ofSeconds(20);

	/** Every change of the best bid or ask. */
	private static final int ALL_QUOTES = 5;

	private static final int SCALE = 5;

	private static final int MAX_MESSAGE = 64 * 1024;

	/** A candle row is about this long, which is close enough for counting. */
	private static final int ROW_BYTES = 150;

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
		.build();

	/** How the timeframe is called, and how many days hold 1000 candles including weekends. */
	private static final Map<Timeframe, Frequency> FREQUENCIES = Map.of(Timeframe.M1, new Frequency("1min", 4),
			Timeframe.M5, new Frequency("5min", 7), Timeframe.M15, new Frequency("15min", 17), Timeframe.H1,
			new Frequency("1hour", 65), Timeframe.H4, new Frequency("4hour", 250), Timeframe.D1,
			new Frequency("1day", 1450));

	private final String apiKey;

	private final URI streamUrl;

	private final HttpClient http;

	private final TiingoApi api;

	private final TiingoBudget budget;

	private final Clock clock;

	private TiingoPriceProvider(PriceProperties.Tiingo properties, HttpClient http, TiingoApi api, Clock clock) {
		this.apiKey = properties.apiKey();
		this.streamUrl = properties.streamUrl();
		this.http = http;
		this.api = api;
		this.budget = new TiingoBudget(properties.requestsPerHour(), properties.megabytesPerMonth(), clock);
		this.clock = clock;
	}

	static TiingoPriceProvider create(PriceProperties.Tiingo properties, Clock clock) {
		if (properties.apiKey().isBlank()) {
			throw new IllegalStateException("PRICE_PROVIDER=tiingo needs a token in PRICE_API_KEY");
		}
		HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
		JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(http);
		requests.setReadTimeout(READ_TIMEOUT);
		RestClient client = RestClient.builder()
			.baseUrl(properties.restUrl())
			.requestFactory(requests)
			.defaultHeader(HttpHeaders.AUTHORIZATION, "Token " + properties.apiKey())
			.build();
		TiingoApi api = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(client))
			.build()
			.createClient(TiingoApi.class);
		return new TiingoPriceProvider(properties, http, api, clock);
	}

	@Override
	public boolean isSimulated() {
		return false;
	}

	@Override
	public List<Candle> candles(Timeframe timeframe, int count) {
		this.budget.request();
		Frequency frequency = FREQUENCIES.get(timeframe);
		LocalDate start = LocalDate.ofInstant(this.clock.instant(), ZoneOffset.UTC).minusDays(frequency.days());
		List<TiingoApi.Row> rows;
		try {
			rows = this.api.prices(start.toString(), frequency.name());
		}
		catch (RestClientResponseException ex) {
			throw new PriceProviderException(explain(ex.getStatusCode()));
		}
		catch (RestClientException ex) {
			// The message can contain the address, but never the token, which is only in a header.
			throw new PriceProviderException("Tiingo could not be reached: " + ex.getMessage());
		}
		if (rows == null || rows.isEmpty()) {
			throw new PriceProviderException("Tiingo sent no candles");
		}
		this.budget.received((long) rows.size() * ROW_BYTES);
		TreeMap<Instant, Candle> candles = new TreeMap<>();
		for (TiingoApi.Row row : rows) {
			Candle candle = toCandle(timeframe, row);
			if (candle != null) {
				candles.merge(candle.time(), candle, Candle::continuedBy);
			}
		}
		List<Candle> all = new ArrayList<>(candles.values());
		return all.subList(Math.max(0, all.size() - count), all.size());
	}

	private static @Nullable Candle toCandle(Timeframe timeframe, TiingoApi.Row row) {
		if (row.date() == null || row.open() == null || row.high() == null || row.low() == null
				|| row.close() == null || row.low().signum() <= 0) {
			return null;
		}
		try {
			return new Candle(timeframe.start(row.date().toInstant()), round(row.open()), round(row.high()),
					round(row.low()), round(row.close()));
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static String explain(HttpStatusCode status) {
		return switch (status.value()) {
			case 401, 403 -> "Tiingo refused the token in PRICE_API_KEY, or the plan does not include this";
			case 429 -> "The limit of the Tiingo plan is used up";
			default -> "Tiingo answered with status " + status.value();
		};
	}

	@Override
	public PriceConnection connect(PriceListener listener) {
		this.budget.checkBytes();
		Connection connection = new Connection(listener);
		try {
			connection.socket = this.http.newWebSocketBuilder()
				.connectTimeout(CONNECT_TIMEOUT)
				.buildAsync(this.streamUrl, connection)
				.get(CONNECT_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
			connection.socket.sendText(subscription(), true).get(CONNECT_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			connection.close();
			throw new PriceProviderException("Interrupted while connecting to Tiingo");
		}
		catch (Exception ex) {
			connection.close();
			throw new PriceProviderException("Could not connect to Tiingo: " + ex.getClass().getSimpleName());
		}
		return connection;
	}

	private String subscription() {
		return JSON.writeValueAsString(Map.of("eventName", "subscribe", "authorization", this.apiKey, "eventData",
				Map.of("thresholdLevel", ALL_QUOTES, "tickers", List.of(TICKER))));
	}

	private static BigDecimal round(BigDecimal price) {
		return price.setScale(SCALE, RoundingMode.HALF_UP);
	}

	private record Frequency(String name, int days) {
	}

	private final class Connection implements PriceConnection, WebSocket.Listener {

		private final PriceListener listener;

		private final StringBuilder text = new StringBuilder();

		private volatile @Nullable WebSocket socket;

		private boolean closed;

		private volatile boolean answered;

		private Connection(PriceListener listener) {
			this.listener = listener;
		}

		@Override
		public @Nullable CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
			this.text.append(data);
			if (this.text.length() > MAX_MESSAGE) {
				lose("Tiingo sent a message that is too long");
				return null;
			}
			if (last) {
				this.answered = true;
				String message = this.text.toString();
				this.text.setLength(0);
				handle(message);
			}
			webSocket.request(1);
			return null;
		}

		@Override
		public @Nullable CompletionStage<?> onClose(WebSocket webSocket, int code, String reason) {
			// Tiingo drops a wrong token without saying anything.
			lose("Tiingo closed the connection with code " + code
					+ (this.answered ? "" : " before sending anything. Is PRICE_API_KEY right?"));
			return null;
		}

		@Override
		public void onError(WebSocket webSocket, Throwable error) {
			lose("The connection to Tiingo broke: " + error.getClass().getSimpleName()
					+ (this.answered ? "" : ". Is PRICE_API_KEY right?"));
		}

		private void handle(String message) {
			if (!TiingoPriceProvider.this.budget.received(message.length())) {
				lose("The monthly data from Tiingo is used up");
				return;
			}
			try {
				JsonNode json = JSON.readTree(message);
				switch (json.path("messageType").asString("")) {
					case "A" -> quote(json.path("data"));
					case "E" -> lose("Tiingo refused the subscription with code "
							+ json.path("response").path("code").asInt(0) + ". Is PRICE_API_KEY right?");
					default -> {
						// I: the subscription is confirmed. H: heartbeat.
					}
				}
			}
			catch (JacksonException ex) {
				log.debug("Ignored a message from Tiingo that is not JSON");
			}
		}

		/** Update type, ticker, time, bid size, bid, mid, ask size, ask. */
		private void quote(JsonNode data) {
			if (data.size() < 8 || !"Q".equals(data.get(0).asString("")) || !TICKER.equals(data.get(1).asString(""))
					|| !data.get(4).isNumber() || !data.get(7).isNumber()) {
				return;
			}
			Tick tick;
			try {
				tick = new Tick(PriceUpdate.SYMBOL, round(data.get(4).decimalValue()),
						round(data.get(7).decimalValue()), OffsetDateTime.parse(data.get(2).asString("")).toInstant());
			}
			catch (RuntimeException ex) {
				log.debug("Ignored a quote from Tiingo that makes no sense");
				return;
			}
			deliver(tick);
		}

		// Calling the listener under the lock is what lets close() promise that no call follows it.
		private synchronized void deliver(Tick tick) {
			if (this.closed) {
				return;
			}
			try {
				this.listener.onTick(tick);
			}
			catch (RuntimeException ex) {
				log.error("A price listener failed", ex);
			}
		}

		private synchronized void lose(String reason) {
			if (this.closed) {
				return;
			}
			close();
			try {
				this.listener.onLost(new PriceProviderException(reason));
			}
			catch (RuntimeException ex) {
				log.error("A price listener failed", ex);
			}
		}

		@Override
		public synchronized void close() {
			this.closed = true;
			WebSocket open = this.socket;
			if (open != null) {
				open.abort();
			}
		}

	}

}
