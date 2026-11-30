package com.tradelume.trade;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Reads the orientation note of a JPEG: 1 (upright) to 8. */
final class ExifOrientation {

	private static final int UPRIGHT = 1;

	private static final byte[] EXIF = "Exif\0\0".getBytes(StandardCharsets.US_ASCII);

	private static final int APP1 = 0xFFE1;

	private static final int START_OF_SCAN = 0xFFDA;

	private static final int ORIENTATION_TAG = 0x0112;

	private ExifOrientation() {
	}

	/** Anything missing or broken counts as upright. */
	static int read(byte[] jpeg) {
		try {
			ByteBuffer buffer = ByteBuffer.wrap(jpeg);
			int position = 2;
			while (true) {
				int marker = buffer.getShort(position) & 0xFFFF;
				int length = buffer.getShort(position + 2) & 0xFFFF;
				if (marker >> 8 != 0xFF || marker == START_OF_SCAN || length < 2) {
					return UPRIGHT;
				}
				int data = position + 4;
				if (marker == APP1 && Arrays.equals(jpeg, data, data + EXIF.length, EXIF, 0, EXIF.length)) {
					return readTiff(buffer.slice(data + EXIF.length, length - 2 - EXIF.length));
				}
				position += 2 + length;
			}
		}
		catch (IndexOutOfBoundsException ex) {
			return UPRIGHT;
		}
	}

	private static int readTiff(ByteBuffer tiff) {
		tiff.order((tiff.get(0) == 'I') ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
		int directory = tiff.getInt(4);
		int entries = tiff.getShort(directory) & 0xFFFF;
		for (int i = 0; i < entries; i++) {
			int entry = directory + 2 + i * 12;
			if ((tiff.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) {
				int value = tiff.getShort(entry + 8) & 0xFFFF;
				return (value >= 1 && value <= 8) ? value : UPRIGHT;
			}
		}
		return UPRIGHT;
	}

}
