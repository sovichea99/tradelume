package com.tradelume.trade;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.Semaphore;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import com.tradelume.common.error.ApiException;
import org.springframework.stereotype.Component;

/**
 * Reads an uploaded PNG or JPEG and writes it again from its pixels alone, so that nothing else in the
 * file survives: no GPS position, no text, nothing appended to it.
 */
@Component
class ImageCleaner {

	private static final long MAX_PIXELS = 20_000_000;

	private static final float JPEG_QUALITY = 0.9f;

	/** A decoded image takes up to 80 MB, so only a few at a time. */
	private final Semaphore slots = new Semaphore(2, true);

	Image clean(byte[] content) {
		this.slots.acquireUninterruptibly();
		try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw unreadable();
			}
			ImageReader reader = readers.next();
			try {
				return clean(reader, input, content);
			}
			finally {
				reader.dispose();
			}
		}
		// The readers of the JDK also throw unchecked exceptions for broken files.
		catch (IOException | IllegalArgumentException | IndexOutOfBoundsException | NegativeArraySizeException
				| IllegalStateException | NullPointerException | ArithmeticException ex) {
			throw unreadable();
		}
		finally {
			this.slots.release();
		}
	}

	private static Image clean(ImageReader reader, ImageInputStream input, byte[] content) throws IOException {
		boolean jpeg = switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
			case "jpeg" -> true;
			case "png" -> false;
			default -> throw unreadable();
		};
		reader.setInput(input, true, true);
		// Reads only the header. The pixels are decoded after the check.
		if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
			throw ApiException.invalid("file", "must have at most 20 megapixels");
		}
		BufferedImage image = reader.read(0);
		return jpeg ? new Image(writeJpeg(upright(image, ExifOrientation.read(content))), "jpg")
				: new Image(writePng(image), "png");
	}

	private static byte[] writePng(BufferedImage image) throws IOException {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "png", output)) {
			throw unreadable();
		}
		return output.toByteArray();
	}

	private static byte[] writeJpeg(BufferedImage image) throws IOException {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(output)) {
			writer.setOutput(stream);
			ImageWriteParam parameters = writer.getDefaultWriteParam();
			parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			parameters.setCompressionQuality(JPEG_QUALITY);
			writer.write(null, new IIOImage(image, null, null), parameters);
		}
		finally {
			writer.dispose();
		}
		return output.toByteArray();
	}

	/** Cameras store a photo as the sensor saw it, with a note how to turn it. The note is not kept, so turn it. */
	private static BufferedImage upright(BufferedImage image, int orientation) {
		int width = image.getWidth();
		int height = image.getHeight();
		AffineTransform transform = switch (orientation) {
			case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0);
			case 3 -> new AffineTransform(-1, 0, 0, -1, width, height);
			case 4 -> new AffineTransform(1, 0, 0, -1, 0, height);
			case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
			case 6 -> new AffineTransform(0, 1, -1, 0, height, 0);
			case 7 -> new AffineTransform(0, -1, -1, 0, height, width);
			case 8 -> new AffineTransform(0, -1, 1, 0, 0, width);
			default -> new AffineTransform();
		};
		boolean turned = orientation >= 5 && orientation <= 8;
		BufferedImage result = new BufferedImage(turned ? height : width, turned ? width : height,
				BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = result.createGraphics();
		try {
			graphics.setColor(Color.WHITE);
			graphics.fillRect(0, 0, result.getWidth(), result.getHeight());
			graphics.drawImage(image, transform, null);
		}
		finally {
			graphics.dispose();
		}
		return result;
	}

	private static ApiException unreadable() {
		return ApiException.invalid("file", "must be a readable PNG or JPEG image");
	}

	record Image(byte[] content, String extension) {
	}

}
