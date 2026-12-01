package com.tradelume.price;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.tradelume.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Uses real WebSocket connections and hand-written STOMP frames, so that bad clients can be tried too. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "app.price.socket.authenticate-within=2s")
@Timeout(30)
class PriceSocketTests extends IntegrationTest {

	private static final String ORIGIN = "http://localhost:3000";

	private static final String SUBSCRIBE = "SUBSCRIBE\nid:0\ndestination:/topic/xauusd\n\n\0";

	@LocalServerPort
	private int port;

	@Autowired
	private JwtEncoder encoder;

	@Autowired
	private FakePriceProvider provider;

	@Autowired
	private PriceSocketSessions sessions;

	private final List<Client> clients = new ArrayList<>();

	private String user;

	@BeforeEach
	void createUser() {
		this.user = UUID.randomUUID().toString();
	}

	@AfterEach
	void disconnect() throws Exception {
		this.clients.forEach((client) -> client.socket.abort());
		while (this.sessions.count() > 0) {
			Thread.sleep(10);
		}
	}

	@Test
	void sendsPrices() throws Exception {
		Client client = connected();
		client.send(SUBSCRIBE);

		Frame first = client.next();
		Frame second = client.next();

		assertThat(first.command).isEqualTo("MESSAGE");
		assertThat(first.header("destination")).isEqualTo("/topic/xauusd");
		assertThat(JsonPath.<String>read(first.body, "$.symbol")).isEqualTo("XAUUSD");
		assertThat(JsonPath.<String>read(first.body, "$.status")).isEqualTo("LIVE");
		assertThat(JsonPath.<String>read(first.body, "$.candle.time")).endsWith(":00Z");
		assertThat(JsonPath.<Object>read(first.body, "$.candle.high")).isInstanceOf(String.class);
		String bid = JsonPath.read(first.body, "$.bid");
		String ask = JsonPath.read(first.body, "$.ask");
		assertThat(new BigDecimal(ask)).isGreaterThan(new BigDecimal(bid));
		assertThat(Instant.parse(JsonPath.read(second.body, "$.time")))
			.isAfter(Instant.parse(JsonPath.<String>read(first.body, "$.time")));
	}

	@Test
	void everyClientGetsTheSamePricesFromOneConnection() throws Exception {
		List<Client> all = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			this.user = UUID.randomUUID().toString();
			all.add(connected());
		}
		for (Client client : all) {
			client.send(SUBSCRIBE);
		}
		List<List<String>> received = new ArrayList<>();
		for (Client client : all) {
			List<String> bodies = new ArrayList<>();
			for (int i = 0; i < 8; i++) {
				bodies.add(client.next().body);
			}
			received.add(bodies);
		}
		for (List<String> bodies : received) {
			assertThat(bodies).containsAnyElementsOf(received.getFirst());
			assertThat(bodies.stream().map((body) -> Instant.parse(JsonPath.read(body, "$.time"))).toList()).isSorted();
		}
		assertThat(this.provider.openConnections()).isOne();
	}

	@Test
	void sendsNothingWithoutASubscriptionAndAfterUnsubscribing() throws Exception {
		Client client = connected();
		assertThat(client.frames.poll(800, TimeUnit.MILLISECONDS)).isNull();
		client.send(SUBSCRIBE);
		client.next();
		client.send("UNSUBSCRIBE\nid:0\n\n\0");
		Thread.sleep(500);
		client.frames.clear();
		assertThat(client.frames.poll(800, TimeUnit.MILLISECONDS)).isNull();

		client.send(SUBSCRIBE);
		assertThat(client.next().command).isEqualTo("MESSAGE");
	}

	@Test
	void aBrokenTokenIsRefused() throws Exception {
		List<String> headers = List.of("", "Authorization:garbage\n", "Authorization:Bearer garbage\n",
				"Authorization:Bearer \n", "Authorization:Bearer " + token(Instant.now().minusSeconds(2)) + "\n",
				"Authorization:Bearer " + token(Instant.now().plusSeconds(60)) + "x\n",
				"Authorization:" + token(Instant.now().plusSeconds(60)) + "\n");
		for (String header : headers) {
			Client client = open(ORIGIN);
			client.send("CONNECT\naccept-version:1.2\n" + header + "\n\0");
			client.expectRefused("UNAUTHORIZED");
		}
	}

	@Test
	void aTokenInTheAddressIsNotEnough() throws Exception {
		Client client = open(ORIGIN, "?access_token=" + token(Instant.now().plusSeconds(60)));
		client.send("CONNECT\naccept-version:1.2\n\n\0");
		client.expectRefused("UNAUTHORIZED");
	}

	@ParameterizedTest
	@ValueSource(strings = { SUBSCRIBE, "\n", "SEND\ndestination:/topic/xauusd\n\nx\0", "DISCONNECT\n\n\0" })
	void everythingNeedsConnectingFirst(String frame) throws Exception {
		Client client = open(ORIGIN);
		client.send(frame);
		client.expectRefused("FORBIDDEN");
	}

	@ParameterizedTest
	@ValueSource(strings = { "SUBSCRIBE\nid:0\ndestination:/topic/other\n\n\0",
			"SUBSCRIBE\nid:0\ndestination:/topic/**\n\n\0", "SUBSCRIBE\nid:0\ndestination:/topic/*\n\n\0",
			"SUBSCRIBE\nid:0\ndestination:/user/queue/x\n\n\0", "SUBSCRIBE\nid:0\ndestination:/topic/xauusd/\n\n\0",
			"SUBSCRIBE\nid:0\n\n\0", "SEND\ndestination:/topic/xauusd\n\n{\"bid\":\"1\"}\0",
			"SEND\ndestination:/app/x\n\nx\0", "BEGIN\ntransaction:1\n\n\0", "ACK\nid:1\n\n\0",
			"CONNECTED\nversion:1.2\n\n\0", "MESSAGE\ndestination:/topic/xauusd\nmessage-id:1\nsubscription:0\n\nx\0" })
	void everythingElseIsRefused(String frame) throws Exception {
		Client client = connected();
		client.send(frame);
		client.expectRefused("FORBIDDEN");
	}

	@Test
	void aClientCannotReachOtherClients() throws Exception {
		Client victim = connected();
		victim.send(SUBSCRIBE);
		victim.next();
		Client attacker = connected();
		attacker.send("SEND\ndestination:/topic/xauusd\n\n{\"bid\":\"1.00\"}\0");
		attacker.expectRefused("FORBIDDEN");
		for (int i = 0; i < 5; i++) {
			assertThat(JsonPath.<String>read(victim.next().body, "$.bid")).isNotEqualTo("1.00");
		}
	}

	@Test
	void oneSubscriptionPerConnection() throws Exception {
		Client client = connected();
		client.send(SUBSCRIBE);
		client.next();
		client.send("SUBSCRIBE\nid:1\ndestination:/topic/xauusd\n\n\0");
		client.expectRefused("FORBIDDEN");
	}

	@Test
	void connectingTwiceIsRefused() throws Exception {
		Client client = connected();
		client.connect(token(Instant.now().plusSeconds(600)));
		client.expectRefused("FORBIDDEN");
	}

	@Test
	void fiveConnectionsPerUser() throws Exception {
		List<Client> open = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			open.add(connected());
		}
		Client sixth = open(ORIGIN);
		sixth.connect(token(Instant.now().plusSeconds(60)));
		sixth.expectRefused("TOO_MANY_CONNECTIONS");

		String first = this.user;
		this.user = UUID.randomUUID().toString();
		connected();

		this.user = first;
		open.getFirst().socket.sendClose(WebSocket.NORMAL_CLOSURE, "").join();
		while (this.sessions.count() > 5) {
			Thread.sleep(10);
		}
		connected();
	}

	@Test
	void endsWithTheToken() throws Exception {
		Client client = open(ORIGIN);
		client.connect(token(Instant.now().plusSeconds(3)));
		assertThat(client.next().command).isEqualTo("CONNECTED");
		client.send(SUBSCRIBE);
		client.next();
		assertThat(client.closed.get(10, TimeUnit.SECONDS)).isEqualTo(4401);
	}

	@Test
	void stopsWaitingForSomeoneWhoDoesNotConnect() throws Exception {
		Client client = open(ORIGIN);
		// What counts is that it is closed. On a busy machine the code can get lost on the way (1006).
		assertThat(client.closed.get(20, TimeUnit.SECONDS)).isIn(1008, 1006);
	}

	@ParameterizedTest
	@ValueSource(strings = { "https://evil.example", "http://localhost:3001", "https://localhost:3000", "null" })
	void otherSitesCannotConnect(String origin) {
		assertThatThrownBy(() -> open(origin)).isInstanceOf(CompletionException.class)
			.hasCauseInstanceOf(WebSocketHandshakeException.class)
			.satisfies((ex) -> assertThat(((WebSocketHandshakeException) ex.getCause()).getResponse().statusCode())
				.isEqualTo(403));
	}

	@Test
	void largeFramesCloseTheConnection() throws Exception {
		Client client = connected();
		client.send("SUBSCRIBE\nid:0\ndestination:/topic/xauusd\nx:" + "a".repeat(20_000) + "\n\n\0");
		client.closed.get(10, TimeUnit.SECONDS);
	}

	@Test
	void nonsenseDoesNotReachOthers() throws Exception {
		Client good = connected();
		good.send(SUBSCRIBE);
		for (String nonsense : List.of("hello", "\0\0\0", "SEND", "\u0000SUBSCRIBE\n\n", "GET / HTTP/1.1\n\n\0")) {
			Client bad = connectedAs(UUID.randomUUID().toString());
			bad.send(nonsense);
		}
		good.frames.clear();
		assertThat(good.next().command).isEqualTo("MESSAGE");
	}

	private Client connected() throws Exception {
		return connectedAs(this.user);
	}

	private Client connectedAs(String user) throws Exception {
		this.user = user;
		Client client = open(ORIGIN);
		client.connect(token(Instant.now().plusSeconds(60)));
		assertThat(client.next().command).isEqualTo("CONNECTED");
		return client;
	}

	private Client open(String origin) {
		return open(origin, "");
	}

	private Client open(String origin, String query) {
		Client client = new Client();
		client.socket = HttpClient.newHttpClient()
			.newWebSocketBuilder()
			.header("Origin", origin)
			.subprotocols("v12.stomp")
			.buildAsync(URI.create("ws://localhost:" + this.port + "/ws" + query), client)
			.join();
		this.clients.add(client);
		return client;
	}

	private String token(Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer("tradelume")
			.subject(this.user)
			.issuedAt(expiresAt.minusSeconds(900))
			.expiresAt(expiresAt)
			.build();
		return this.encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

	private static final class Client implements WebSocket.Listener {

		private final LinkedBlockingQueue<Frame> frames = new LinkedBlockingQueue<>();

		private final CompletableFuture<Integer> closed = new CompletableFuture<>();

		private final StringBuilder text = new StringBuilder();

		private WebSocket socket;

		void send(String frame) {
			this.socket.sendText(frame, true).join();
		}

		void connect(String token) {
			send("CONNECT\naccept-version:1.2\nheart-beat:0,0\nAuthorization:Bearer " + token + "\n\n\0");
		}

		Frame next() throws InterruptedException {
			Frame frame = this.frames.poll(10, TimeUnit.SECONDS);
			assertThat(frame).as("a frame").isNotNull();
			return frame;
		}

		void expectRefused(String reason) throws Exception {
			Frame frame = next();
			while (frame.command.equals("MESSAGE")) {
				frame = next();
			}
			assertThat(frame.command).isEqualTo("ERROR");
			assertThat(frame.header("message")).isEqualTo(reason);
			assertThat(frame.body).isEmpty();
			this.closed.get(10, TimeUnit.SECONDS);
		}

		@Override
		public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
			this.text.append(data);
			if (last) {
				String frame = this.text.toString();
				this.text.setLength(0);
				if (!frame.isBlank()) {
					this.frames.add(Frame.parse(frame));
				}
			}
			socket.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
			this.closed.complete(code);
			return null;
		}

		@Override
		public void onError(WebSocket socket, Throwable error) {
			this.closed.complete(-1);
		}

	}

	private record Frame(String command, List<String> headers, String body) {

		static Frame parse(String text) {
			String[] parts = text.split("\n\n", 2);
			List<String> lines = parts[0].lines().toList();
			return new Frame(lines.getFirst(), lines.subList(1, lines.size()), parts[1].replace("\0", "").strip());
		}

		String header(String name) {
			return this.headers.stream()
				.filter((line) -> line.startsWith(name + ":"))
				.map((line) -> line.substring(name.length() + 1))
				.findFirst()
				.orElse(null);
		}

	}

}
