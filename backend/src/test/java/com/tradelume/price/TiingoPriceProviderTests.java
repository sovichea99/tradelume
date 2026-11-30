package com.tradelume.price;

import java.math.BigDecimal;
import java.net.Socket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@Timeout(value = 30, threadMode = ThreadMode.SEPARATE_THREAD)
class TiingoPriceProviderTests {

	private static final String KEY = "very-secret-token";

	private static final String QUOTE = """
			{"service":"fx","messageType":"A","data":["Q","xauusd","2026-11-30T16:29:29.257000+00:00",1000000.0,3627.78,3627.83,1000000.0,3627.88]}""";

	private volatile Instant now = Instant.parse("2026-12-01T12:00:00Z");

	private PretendTiingo tiingo;

	private TiingoPriceProvider provider;

	private final Recorder recorder = new Recorder();

	@BeforeEach
	void start() throws Exception {
		this.tiingo = new PretendTiingo();
		this.provider = provider(900);
	}

	@AfterEach
	void stop() throws Exception {
		this.tiingo.close();
	}

	@Test
	void subscribesToGold() throws Exception {
		PriceConnection connection = this.provider.connect(this.recorder);
		String message = this.tiingo.received.take();
		assertThat(JsonPath.<String>read(message, "$.eventName")).isEqualTo("subscribe");
		assertThat(JsonPath.<String>read(message, "$.authorization")).isEqualTo(KEY);
		assertThat(JsonPath.<Integer>read(message, "$.eventData.thresholdLevel")).isEqualTo(5);
		assertThat(JsonPath.<List<String>>read(message, "$.eventData.tickers")).containsExactly("xauusd");
		// Not in the address, where it could end up in logs
		assertThat(this.tiingo.requests.getFirst()).doesNotContain(KEY);
		connection.close();
	}

	@Test
	void deliversQuotes() throws Exception {
		this.provider.connect(this.recorder);
		Socket socket = this.tiingo.nextSocket();
		PretendTiingo.send(socket,
				"{\"response\":{\"message\":\"Success\",\"code\":200},\"data\":{\"subscriptionId\":61},\"messageType\":\"I\"}");
		PretendTiingo.send(socket, "{\"response\":{\"message\":\"HeartBeat\",\"code\":200},\"messageType\":\"H\"}");
		PretendTiingo.send(socket, QUOTE);
		await(() -> !this.recorder.ticks.isEmpty());
		Tick tick = this.recorder.ticks.getFirst();
		assertThat(tick.symbol()).isEqualTo("XAUUSD");
		assertThat(tick.bid()).isEqualTo(new BigDecimal("3627.78000"));
		assertThat(tick.ask()).isEqualTo(new BigDecimal("3627.88000"));
		assertThat(tick.time()).isEqualTo(Instant.parse("2026-11-30T16:29:29.257Z"));
		assertThat(this.recorder.lost).isEmpty();
	}

	@Test
	void ignoresWhatMakesNoSense() throws Exception {
		this.provider.connect(this.recorder);
		Socket socket = this.tiingo.nextSocket();
		for (String message : List.of("", "x", "[]", "null", "{}", "{\"messageType\":\"A\"}",
				"{\"messageType\":\"A\",\"data\":[]}", QUOTE.replace("\"Q\"", "\"T\""),
				QUOTE.replace("xauusd", "eurusd"), QUOTE.replace("3627.78", "null"),
				QUOTE.replace("3627.78", "\"3627.78\""), QUOTE.replace("3627.78", "-1"),
				QUOTE.replace("3627.88", "3000.0"), QUOTE.replace("2026-11-30T16:29:29.257000+00:00", "yesterday"),
				QUOTE.substring(0, 60))) {
			PretendTiingo.send(socket, message);
		}
		PretendTiingo.send(socket, QUOTE);
		await(() -> !this.recorder.ticks.isEmpty());
		assertThat(this.recorder.ticks).hasSize(1);
		assertThat(this.recorder.lost).isEmpty();
	}

	@Test
	void reportsARefusedTokenWithoutShowingIt() throws Exception {
		this.provider.connect(this.recorder);
		PretendTiingo.send(this.tiingo.nextSocket(), "{\"messageType\":\"E\",\"response\":{\"code\":401,\"message\":\"bad "
				+ KEY + "\"}}");
		await(() -> !this.recorder.lost.isEmpty());
		assertThat(this.recorder.lost.getFirst()).hasMessageContaining("401")
			.hasMessageContaining("PRICE_API_KEY")
			.hasMessageNotContaining(KEY);
	}

	@Test
	void reportsALostConnectionOnce() throws Exception {
		this.provider.connect(this.recorder);
		this.tiingo.nextSocket().close();
		await(() -> !this.recorder.lost.isEmpty());
		Thread.sleep(200);
		assertThat(this.recorder.lost).hasSize(1);
		assertThat(this.recorder.lost.getFirst()).hasMessageContaining("PRICE_API_KEY");
	}

	@Test
	void sendsNothingAfterClose() throws Exception {
		PriceConnection connection = this.provider.connect(this.recorder);
		Socket socket = this.tiingo.nextSocket();
		PretendTiingo.send(socket, QUOTE);
		await(() -> !this.recorder.ticks.isEmpty());
		connection.close();
		try {
			PretendTiingo.send(socket, QUOTE);
		}
		catch (java.io.IOException ex) {
			// Already closed
		}
		Thread.sleep(200);
		assertThat(this.recorder.ticks).hasSize(1);
		assertThat(this.recorder.lost).isEmpty();
	}

	@Test
	void endsWithEndlessMessages() throws Exception {
		this.provider.connect(this.recorder);
		PretendTiingo.send(this.tiingo.nextSocket(), "x".repeat(200_000));
		await(() -> !this.recorder.lost.isEmpty());
	}

	@Test
	void reportsThatItCannotConnect() throws Exception {
		this.tiingo.close();
		assertThatExceptionOfType(PriceProviderException.class).isThrownBy(() -> this.provider.connect(this.recorder))
			.withMessageNotContaining(KEY);
	}

	@Test
	void stopsBeforeTheMonthlyDataIsUsedUp() throws Exception {
		this.provider = provider(1);
		this.provider.connect(this.recorder);
		Socket socket = this.tiingo.nextSocket();
		String padded = QUOTE.replace("{\"service\"", "{\"pad\":\"" + "x".repeat(50_000) + "\",\"service\"");
		for (int i = 0; i < 19; i++) {
			PretendTiingo.send(socket, padded);
		}
		await(() -> this.recorder.ticks.size() == 19);
		assertThat(this.recorder.lost).isEmpty();
		PretendTiingo.send(socket, padded);
		await(() -> !this.recorder.lost.isEmpty());
		assertThat(this.recorder.lost.getFirst()).hasMessageContaining("used up");
		assertThatExceptionOfType(PriceProviderException.class).isThrownBy(() -> this.provider.connect(this.recorder));
		assertThatExceptionOfType(PriceProviderException.class)
			.isThrownBy(() -> this.provider.candles(Timeframe.M1, 10));
		assertThat(this.tiingo.requests).hasSize(1);

		// Midnight in New York
		this.now = Instant.parse("2027-01-01T05:00:00Z");
		this.provider.connect(this.recorder).close();
	}

	@ParameterizedTest
	@CsvSource({ "M1, 1min, 2026-11-27", "M5, 5min, 2026-11-24", "M15, 15min, 2026-11-14", "H1, 1hour, 2026-09-27",
			"H4, 4hour, 2026-03-26", "D1, 1day, 2022-12-12" })
	void asksForCandles(Timeframe timeframe, String frequency, String start) {
		this.tiingo.body = row("2026-12-01T00:00:00.000Z", "3600.1", "3601.2", "3599.3", "3600.4");
		assertThat(this.provider.candles(timeframe, 1000)).hasSize(1);
		String request = this.tiingo.requests.getFirst();
		assertThat(request).contains("GET /tiingo/fx/xauusd/prices?", "startDate=" + start, "resampleFreq=" + frequency)
			.containsIgnoringCase("Authorization: Token " + KEY);
		assertThat(request.lines().findFirst().orElseThrow()).doesNotContain(KEY);
	}

	@Test
	void readsCandlesExactlyAndInOrder() {
		this.tiingo.body = row("2026-12-01T11:58:00.000Z", "3600.1", "3601.23456", "3599.3", "3600.4") + ","
				+ row("2026-12-01T11:56:00+00:00", "3590", "3590", "3590", "3590") + ","
				+ row("2026-12-01T18:57:00+07:00", "3595", "3596", "3594", "3595.5");
		this.tiingo.body = "[" + this.tiingo.body.replace("[", "").replace("]", "") + "]";
		List<Candle> candles = this.provider.candles(Timeframe.M1, 1000);
		assertThat(candles).extracting(Candle::time)
			.containsExactly(Instant.parse("2026-12-01T11:56:00Z"), Instant.parse("2026-12-01T11:57:00Z"),
					Instant.parse("2026-12-01T11:58:00Z"));
		assertThat(candles.getLast().high()).isEqualTo(new BigDecimal("3601.23456"));
		assertThat(candles.getLast().open()).isEqualTo(new BigDecimal("3600.10"));
		assertThat(this.provider.candles(Timeframe.M1, 2)).hasSize(2);
	}

	@Test
	void skipsBrokenRows() {
		this.tiingo.body = "[{},{\"date\":null},{\"date\":\"2026-12-01T11:00:00Z\",\"open\":1,\"high\":null,\"low\":1,\"close\":1},"
				+ "{\"date\":\"2026-12-01T11:01:00Z\",\"open\":5,\"high\":1,\"low\":9,\"close\":5},"
				+ "{\"date\":\"2026-12-01T11:02:00Z\",\"open\":0,\"high\":0,\"low\":0,\"close\":0},"
				+ "{\"date\":\"2026-12-01T11:03:00Z\",\"open\":5,\"high\":6,\"low\":4,\"close\":5,\"new\":true}]";
		assertThat(this.provider.candles(Timeframe.M1, 10)).singleElement()
			.extracting(Candle::time)
			.isEqualTo(Instant.parse("2026-12-01T11:03:00Z"));
	}

	@ParameterizedTest
	@CsvSource({ "401, PRICE_API_KEY", "403, PRICE_API_KEY", "429, limit", "500, 500" })
	void explainsErrors(int status, String text) {
		this.tiingo.status = status;
		this.tiingo.body = "{\"detail\":\"" + KEY + "\"}";
		assertThatExceptionOfType(PriceProviderException.class).isThrownBy(() -> this.provider.candles(Timeframe.M1, 10))
			.withMessageContaining(text)
			.withMessageNotContaining(KEY)
			.withNoCause();
	}

	@ParameterizedTest
	@ValueSource(strings = { "[]", "null", "{}", "not json", "[1]" })
	void reportsAnswersItCannotUse(String body) {
		this.tiingo.body = body;
		assertThatExceptionOfType(PriceProviderException.class)
			.isThrownBy(() -> this.provider.candles(Timeframe.M1, 10))
			.withMessageNotContaining(KEY);
	}

	@Test
	void staysBelowTheHourlyRequests() {
		this.tiingo.body = row("2026-12-01T11:00:00Z", "1", "1", "1", "1");
		for (int i = 0; i < 40; i++) {
			this.provider.candles(Timeframe.M1, 10);
		}
		assertThatExceptionOfType(PriceProviderException.class).isThrownBy(() -> this.provider.candles(Timeframe.M1, 10))
			.withMessageContaining("used up");
		assertThat(this.tiingo.requests).hasSize(40);
		this.now = this.now.plus(Duration.ofHours(1));
		assertThat(this.provider.candles(Timeframe.M1, 10)).hasSize(1);
	}

	@Test
	void theKeyIsNotInTheSettingsText() {
		assertThat(properties(900).toString()).doesNotContain(KEY);
		assertThat(new PriceProperties("tiingo", null, null, properties(900), null).toString()).doesNotContain(KEY);
	}

	private TiingoPriceProvider provider(int megabytes) {
		return TiingoPriceProvider.create(properties(megabytes), new Clock() {
			@Override
			public Instant instant() {
				return TiingoPriceProviderTests.this.now;
			}

			@Override
			public ZoneId getZone() {
				return ZoneOffset.UTC;
			}

			@Override
			public Clock withZone(ZoneId zone) {
				return this;
			}
		});
	}

	private PriceProperties.Tiingo properties(int megabytes) {
		return new PriceProperties.Tiingo(KEY, this.tiingo.streamUrl(), this.tiingo.restUrl(), 40, megabytes);
	}

	private static String row(String date, String open, String high, String low, String close) {
		return "[{\"date\":\"%s\",\"ticker\":\"xauusd\",\"open\":%s,\"high\":%s,\"low\":%s,\"close\":%s}]".formatted(date,
				open, high, low, close);
	}

	private static void await(BooleanSupplier condition) throws InterruptedException {
		while (!condition.getAsBoolean()) {
			Thread.sleep(5);
		}
	}

	private static final class Recorder implements PriceListener {

		private final List<Tick> ticks = new CopyOnWriteArrayList<>();

		private final List<Throwable> lost = new CopyOnWriteArrayList<>();

		@Override
		public void onTick(Tick tick) {
			this.ticks.add(tick);
		}

		@Override
		public void onLost(Throwable cause) {
			this.lost.add(cause);
		}

	}

}
