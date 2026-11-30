package com.tradelume.trade;

import java.util.UUID;

import com.tradelume.common.error.ApiException;
import com.tradelume.common.storage.FileStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

/** Not transactional itself, so that no database connection is held while an image is processed. */
@Service
class ScreenshotService {

	private static final Logger log = LoggerFactory.getLogger(ScreenshotService.class);

	private final TradeService trades;

	private final ImageCleaner images;

	private final FileStorage storage;

	ScreenshotService(TradeService trades, ImageCleaner images, FileStorage storage) {
		this.trades = trades;
		this.images = images;
		this.storage = storage;
	}

	Trade upload(UUID userId, UUID tradeId, byte[] content) {
		this.trades.checkChangeable(userId, tradeId);
		ImageCleaner.Image image = this.images.clean(content);
		String key = UUID.randomUUID() + "." + image.extension();
		this.storage.store(key, image.content());
		try {
			this.trades.replaceScreenshot(userId, tradeId, key).ifPresent(this::discard);
		}
		catch (RuntimeException ex) {
			discard(key);
			throw ex;
		}
		return this.trades.get(userId, tradeId);
	}

	Screenshot load(UUID userId, UUID tradeId) {
		String key = this.trades.get(userId, tradeId).getScreenshotKey();
		if (key == null) {
			throw notFound();
		}
		byte[] content = this.storage.load(key).orElseThrow(ScreenshotService::notFound);
		return new Screenshot(content, key.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG);
	}

	void remove(UUID userId, UUID tradeId) {
		this.trades.replaceScreenshot(userId, tradeId, null).ifPresent(this::discard);
	}

	/** The trade no longer points to the file, so a failure only wastes space and must not fail the request. */
	void discard(String key) {
		try {
			this.storage.delete(key);
		}
		catch (RuntimeException ex) {
			log.error("Could not delete file {}", key, ex);
		}
	}

	private static ApiException notFound() {
		return ApiException.notFound("Screenshot not found.");
	}

	record Screenshot(byte[] content, MediaType type) {
	}

}
