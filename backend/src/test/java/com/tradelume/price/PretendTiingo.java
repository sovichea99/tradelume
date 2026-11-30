package com.tradelume.price;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;

/** A tiny server that speaks just enough HTTP and WebSocket to stand in for Tiingo. */
class PretendTiingo implements AutoCloseable {

	final BlockingQueue<String> received = new LinkedBlockingQueue<>();

	final List<String> requests = new CopyOnWriteArrayList<>();

	volatile int status = 200;

	volatile String body = "[]";

	private final ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());

	private final BlockingQueue<Socket> sockets = new LinkedBlockingQueue<>();

	PretendTiingo() throws IOException {
		Thread.ofVirtual().start(() -> {
			while (!this.server.isClosed()) {
				try {
					Socket socket = this.server.accept();
					Thread.ofVirtual().start(() -> serve(socket));
				}
				catch (IOException ex) {
					return;
				}
			}
		});
	}

	URI streamUrl() {
		return URI.create("ws://localhost:" + this.server.getLocalPort() + "/fx");
	}

	URI restUrl() {
		return URI.create("http://localhost:" + this.server.getLocalPort());
	}

	Socket nextSocket() throws InterruptedException {
		return this.sockets.take();
	}

	static void send(Socket socket, String text) throws IOException {
		byte[] payload = text.getBytes(StandardCharsets.UTF_8);
		ByteArrayOutputStream frame = new ByteArrayOutputStream();
		frame.write(0x81);
		if (payload.length < 126) {
			frame.write(payload.length);
		}
		else if (payload.length < 65536) {
			frame.write(126);
			frame.write(payload.length >> 8);
			frame.write(payload.length & 0xFF);
		}
		else {
			frame.write(127);
			for (int shift = 56; shift >= 0; shift -= 8) {
				frame.write((int) ((long) payload.length >> shift) & 0xFF);
			}
		}
		frame.writeBytes(payload);
		socket.getOutputStream().write(frame.toByteArray());
		socket.getOutputStream().flush();
	}

	private void serve(Socket socket) {
		try {
			DataInputStream input = new DataInputStream(socket.getInputStream());
			StringBuilder head = new StringBuilder();
			while (!head.toString().endsWith("\r\n\r\n")) {
				head.append((char) input.readUnsignedByte());
			}
			this.requests.add(head.toString());
			String key = head.toString()
				.lines()
				.filter((line) -> line.toLowerCase().startsWith("sec-websocket-key:"))
				.map((line) -> line.substring(line.indexOf(':') + 1).strip())
				.findFirst()
				.orElse(null);
			if (key == null) {
				answer(socket);
				return;
			}
			String accept = Base64.getEncoder()
				.encodeToString(MessageDigest.getInstance("SHA-1")
					.digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes()));
			socket.getOutputStream()
				.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
						+ "Sec-WebSocket-Accept: " + accept + "\r\n\r\n")
					.getBytes());
			this.sockets.add(socket);
			while (true) {
				input.readUnsignedByte();
				int length = input.readUnsignedByte() & 0x7F;
				if (length == 126) {
					length = input.readUnsignedShort();
				}
				byte[] mask = input.readNBytes(4);
				byte[] payload = input.readNBytes(length);
				for (int i = 0; i < payload.length; i++) {
					payload[i] ^= mask[i % 4];
				}
				this.received.add(new String(payload, StandardCharsets.UTF_8));
			}
		}
		catch (Exception ex) {
			// The client is gone.
		}
	}

	private void answer(Socket socket) throws IOException {
		byte[] content = this.body.getBytes(StandardCharsets.UTF_8);
		socket.getOutputStream()
			.write(("HTTP/1.1 " + this.status + " X\r\nContent-Type: application/json\r\nContent-Length: "
					+ content.length + "\r\nConnection: close\r\n\r\n")
				.getBytes());
		socket.getOutputStream().write(content);
		socket.close();
	}

	@Override
	public void close() throws IOException {
		this.server.close();
		for (Socket socket : this.sockets) {
			socket.close();
		}
	}

}
