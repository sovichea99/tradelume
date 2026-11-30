package com.tradelume.trade;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

import com.tradelume.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;

class ScreenshotTests extends ApiTest {

	private static final Path FOLDER = Path.of("target/test-uploads");

	private static final String SECRET = "secret-position-11.5564N-104.9282E";

	@Autowired
	private MockMvc mvc;

	private UUID user;

	private String account;

	private String trade;

	@BeforeEach
	void createTrade() {
		this.user = newUser();
		this.account = post(this.user, "/accounts",
				"{\"type\":\"PERSONAL\",\"currency\":\"USD\",\"name\":\"A\",\"startBalance\":\"1000\"}")
			.expect(201)
			.json("$.id");
		this.trade = newTrade();
	}

	@ParameterizedTest
	@CsvSource({ "png, image/png", "jpeg, image/jpeg" })
	void uploadsAndReturnsTheImage(String format, String type) throws Exception {
		assertThat(get(this.user, "/trades/" + this.trade).<Boolean>json("$.hasScreenshot")).isFalse();

		var uploaded = upload(image(format, 40, 20));

		assertThat(uploaded.getStatus()).isEqualTo(200);
		assertThat(uploaded.getContentAsString()).contains("\"hasScreenshot\":true").doesNotContain("screenshotKey");
		var response = download(this.user);
		assertThat(response.getContentType()).isEqualTo(type);
		assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
		assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
		BufferedImage result = read(response.getContentAsByteArray());
		assertThat(result.getWidth()).isEqualTo(40);
		assertThat(result.getHeight()).isEqualTo(20);
		assertThat(new Color(result.getRGB(2, 2)).getRed()).isGreaterThan(200);
		assertThat(new Color(result.getRGB(37, 17)).getBlue()).isGreaterThan(200);
		assertThat(get(this.user, "/trades").<Boolean>json("$.items[0].hasScreenshot")).isTrue();
	}

	@Test
	void keepsTransparency() throws Exception {
		BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
		upload(bytes(image, "png"));
		assertThat(read(download(this.user).getContentAsByteArray()).getRGB(1, 1) >>> 24).isZero();
	}

	@Test
	void theNameAndTypeSentByTheClientDoNotMatter() throws Exception {
		var response = this.mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/trades/{id}/screenshot", this.trade)
			.file(new MockMultipartFile("file", "../../evil.html", "text/html", image("png", 4, 4)))
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(this.user))).andReturn().getResponse();
		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(download(this.user).getContentType()).isEqualTo("image/png");
		assertThat(key()).matches("[0-9a-f-]{36}\\.png");
	}

	@Test
	void removesHiddenDataFromJpeg() throws Exception {
		byte[] withExif = withExif(image("jpeg", 40, 20), 1);
		assertThat(text(withExif)).contains(SECRET);
		upload(withExif);
		assertThat(text(download(this.user).getContentAsByteArray())).doesNotContain(SECRET, "Exif");
	}

	@Test
	void removesHiddenDataFromPng() throws Exception {
		byte[] withText = withChunk(image("png", 40, 20), "tEXt", ("GPS\0" + SECRET).getBytes());
		assertThat(text(withText)).contains(SECRET);
		upload(withText);
		assertThat(text(download(this.user).getContentAsByteArray())).doesNotContain(SECRET);
	}

	@ParameterizedTest
	@ValueSource(strings = { "png", "jpeg" })
	void removesAnythingAppended(String format) throws Exception {
		assertThat(upload(concat(image(format, 8, 8), "<script>alert(1)</script>".getBytes())).getStatus()).isEqualTo(200);
		assertThat(text(download(this.user).getContentAsByteArray())).doesNotContain("script");
	}

	/** The picture is red at the top left and blue at the bottom right. */
	@ParameterizedTest
	@CsvSource({ "1, 40, 20, 2, 2", "2, 40, 20, 37, 2", "3, 40, 20, 37, 17", "4, 40, 20, 2, 17", "5, 20, 40, 2, 2",
			"6, 20, 40, 17, 2", "7, 20, 40, 17, 37", "8, 20, 40, 2, 37", "0, 40, 20, 2, 2", "9, 40, 20, 2, 2" })
	void turnsAPhotoUpright(int orientation, int width, int height, int redX, int redY) throws Exception {
		upload(withExif(image("jpeg", 40, 20), orientation));
		BufferedImage result = read(download(this.user).getContentAsByteArray());
		assertThat(result.getWidth()).isEqualTo(width);
		assertThat(result.getHeight()).isEqualTo(height);
		Color red = new Color(result.getRGB(redX, redY));
		assertThat(red.getRed()).isGreaterThan(200);
		assertThat(red.getBlue()).isLessThan(80);
		Color blue = new Color(result.getRGB(width - 1 - redX, height - 1 - redY));
		assertThat(blue.getBlue()).isGreaterThan(200);
	}

	@Test
	void refusesFilesThatAreNotPngOrJpeg() throws Exception {
		List<byte[]> files = new ArrayList<>();
		files.add(new byte[0]);
		files.add("hello".getBytes());
		files.add("<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\"/>".getBytes());
		files.add("RIFF\0\0\0\0WEBPVP8 ".getBytes());
		files.add(image("gif", 8, 8));
		files.add(image("bmp", 8, 8));
		for (byte[] file : files) {
			expectInvalid(upload(file));
		}
		assertThat(key()).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "png", "jpeg" })
	void refusesOrRepairsBrokenImagesWithoutAnError(String format) throws Exception {
		byte[] image = image(format, 64, 64);
		for (int length = 1; length < image.length; length += Math.max(1, image.length / 60)) {
			byte[] cut = java.util.Arrays.copyOf(image, length);
			assertThat(upload(cut).getStatus()).as("cut at %d", length).isIn(200, 400);
		}
		java.util.Random random = new java.util.Random(7);
		for (int i = 0; i < 150; i++) {
			byte[] broken = image.clone();
			for (int j = 0; j < 4; j++) {
				broken[random.nextInt(broken.length)] = (byte) random.nextInt();
			}
			assertThat(upload(broken).getStatus()).as("broken %d", i).isIn(200, 400);
		}
	}

	@Test
	void refusesTooManyPixelsBeforeDecodingThem() throws Exception {
		// 50000 x 50000 in the header of a tiny file
		byte[] bomb = image("png", 4, 4);
		ByteBuffer.wrap(bomb).putInt(16, 50_000).putInt(20, 50_000);
		CRC32 crc = new CRC32();
		crc.update(bomb, 12, 17);
		ByteBuffer.wrap(bomb).putInt(29, (int) crc.getValue());

		var response = upload(bomb);

		expectInvalid(response);
		assertThat(response.getContentAsString()).contains("20 megapixels");
	}

	@Test
	void aNewUploadReplacesTheOldFile() throws Exception {
		upload(image("png", 4, 4));
		String first = key();
		upload(image("jpeg", 8, 8));
		assertThat(key()).isNotEqualTo(first);
		assertThat(FOLDER.resolve(first)).doesNotExist();
		assertThat(FOLDER.resolve(key())).exists();
		assertThat(download(this.user).getContentType()).isEqualTo("image/jpeg");
	}

	@RepeatedTest(3)
	void concurrentUploadsLeaveOneFile() throws Exception {
		Set<Path> before = files();
		byte[] image = image("png", 4, 4);
		CyclicBarrier barrier = new CyclicBarrier(4);
		try (var executor = Executors.newFixedThreadPool(4)) {
			var results = IntStream.range(0, 4).mapToObj((i) -> executor.submit(() -> {
				barrier.await();
				return upload(image).getStatus();
			})).toList();
			for (var result : results) {
				assertThat(result.get()).isEqualTo(200);
			}
		}
		Set<Path> added = files();
		added.removeAll(before);
		assertThat(added).containsExactly(FOLDER.resolve(key()));
	}

	@Test
	void removes() throws Exception {
		upload(image("png", 4, 4));
		String key = key();
		delete(this.user, "/trades/" + this.trade + "/screenshot").expect(204);
		assertThat(FOLDER.resolve(key)).doesNotExist();
		assertThat(download(this.user).getStatus()).isEqualTo(404);
		delete(this.user, "/trades/" + this.trade + "/screenshot").expect(204);
	}

	@Test
	void deletingATradeDeletesItsFile() throws Exception {
		upload(image("png", 4, 4));
		String key = key();
		delete(this.user, "/trades/" + this.trade).expect(204);
		assertThat(FOLDER.resolve(key)).doesNotExist();
		assertThat(key()).isNull();
		assertThat(download(this.user).getStatus()).isEqualTo(404);
		assertThat(upload(image("png", 4, 4)).getStatus()).isEqualTo(404);
	}

	@Test
	void doesNotCountAsAnEditAndSurvivesOne() throws Exception {
		upload(image("png", 4, 4));
		var edited = put(this.user, "/trades/" + this.trade, """
				{ "version": 0, "side": "SELL", "lot": "0.10", "entryPrice": "2650", "openedAt": "2026-01-05T08:00:00Z" }
				""").expect(200);
		assertThat(edited.<Boolean>json("$.hasScreenshot")).isTrue();
		assertThat(download(this.user).getStatus()).isEqualTo(200);
	}

	@Test
	void hidesScreenshotsOfOtherUsers() throws Exception {
		upload(image("png", 4, 4));
		String key = key();
		UUID other = newUser();

		assertThat(download(other).getStatus()).isEqualTo(404);
		assertThat(upload(other, image("png", 4, 4)).getStatus()).isEqualTo(404);
		delete(other, "/trades/" + this.trade + "/screenshot").expectProblem(404, "NOT_FOUND");

		assertThat(key()).isEqualTo(key);
		assertThat(FOLDER.resolve(key)).exists();
	}

	@Test
	void archivedAccountsAreReadOnly() throws Exception {
		upload(image("png", 4, 4));
		Set<Path> before = files();
		delete(this.user, "/accounts/" + this.account).expect(204);
		assertThat(download(this.user).getStatus()).isEqualTo(200);
		assertThat(upload(image("png", 4, 4)).getStatus()).isEqualTo(409);
		delete(this.user, "/trades/" + this.trade + "/screenshot").expectProblem(409, "CONFLICT");
		assertThat(files()).isEqualTo(before);
	}

	@Test
	void needsAFileAndAuthentication() throws Exception {
		var missing = this.mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/trades/{id}/screenshot", this.trade)
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(this.user))).andReturn().getResponse();
		assertThat(missing.getStatus()).isEqualTo(400);
		post(this.user, "/trades/" + this.trade + "/screenshot", "{}").expectProblem(415, "MALFORMED_REQUEST");
		get(null, "/trades/" + this.trade + "/screenshot").expectProblem(401, "UNAUTHORIZED");
	}

	private String newTrade() {
		return post(this.user, "/trades", """
				{ "accountId": "%s", "side": "BUY", "lot": "0.10", "entryPrice": "2650", "openedAt": "2026-01-05T08:00:00Z" }
				""".formatted(this.account)).expect(201).json("$.id");
	}

	private String key() {
		return this.jdbc.sql("SELECT screenshot_key FROM trades WHERE id = ?")
			.param(UUID.fromString(this.trade))
			.query((row, index) -> java.util.Optional.ofNullable(row.getString(1)))
			.single()
			.orElse(null);
	}

	private MockHttpServletResponse upload(byte[] content) throws Exception {
		return upload(this.user, content);
	}

	private MockHttpServletResponse upload(UUID owner, byte[] content) throws Exception {
		return this.mvc
			.perform(MockMvcRequestBuilders.multipart("/api/v1/trades/{id}/screenshot", this.trade)
				.file(new MockMultipartFile("file", "shot.png", "image/png", content))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(owner)))
			.andReturn()
			.getResponse();
	}

	private MockHttpServletResponse download(UUID owner) throws Exception {
		return this.mvc
			.perform(MockMvcRequestBuilders.get("/api/v1/trades/{id}/screenshot", this.trade)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(owner)))
			.andReturn()
			.getResponse();
	}

	private static void expectInvalid(MockHttpServletResponse response) throws Exception {
		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentAsString()).contains("VALIDATION_ERROR", "\"field\":\"file\"");
	}

	private static Set<Path> files() throws IOException {
		if (!Files.exists(FOLDER)) {
			return new java.util.HashSet<>();
		}
		try (var files = Files.list(FOLDER)) {
			return files.collect(Collectors.toSet());
		}
	}

	private static byte[] image(String format, int width, int height) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < width; x++) {
			for (int y = 0; y < height; y++) {
				image.setRGB(x, y, (x < width / 2 && y < height / 2) ? 0xFF0000
						: (x >= width / 2 && y >= height / 2) ? 0x0000FF : 0xFFFFFF);
			}
		}
		return bytes(image, format);
	}

	private static byte[] bytes(BufferedImage image, String format) throws IOException {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		assertThat(ImageIO.write(image, format, output)).isTrue();
		return output.toByteArray();
	}

	private static BufferedImage read(byte[] content) throws IOException {
		return ImageIO.read(new ByteArrayInputStream(content));
	}

	/** Adds an APP1 segment with an orientation and a hidden text. */
	private static byte[] withExif(byte[] jpeg, int orientation) {
		byte[] secret = SECRET.getBytes();
		ByteBuffer tiff = ByteBuffer.allocate(26 + secret.length);
		tiff.put("MM".getBytes()).putShort((short) 42).putInt(8).putShort((short) 1);
		tiff.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
		tiff.putInt(0).put(secret);
		ByteBuffer segment = ByteBuffer.allocate(4 + 6 + tiff.capacity());
		segment.putShort((short) 0xFFE1).putShort((short) (2 + 6 + tiff.capacity()));
		segment.put("Exif\0\0".getBytes()).put(tiff.array());
		return concat(new byte[] { jpeg[0], jpeg[1] }, segment.array(), java.util.Arrays.copyOfRange(jpeg, 2, jpeg.length));
	}

	/** Adds a chunk after the header of a PNG. */
	private static byte[] withChunk(byte[] png, String type, byte[] data) {
		ByteBuffer chunk = ByteBuffer.allocate(12 + data.length);
		chunk.putInt(data.length).put(type.getBytes()).put(data);
		CRC32 crc = new CRC32();
		crc.update(chunk.array(), 4, 4 + data.length);
		chunk.putInt((int) crc.getValue());
		return concat(java.util.Arrays.copyOf(png, 33), chunk.array(), java.util.Arrays.copyOfRange(png, 33, png.length));
	}

	private static byte[] concat(byte[]... parts) {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		for (byte[] part : parts) {
			output.writeBytes(part);
		}
		return output.toByteArray();
	}

	private static String text(byte[] content) {
		return new String(content, StandardCharsets.ISO_8859_1);
	}

}
