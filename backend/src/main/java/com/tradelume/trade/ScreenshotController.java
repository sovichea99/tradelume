package com.tradelume.trade;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import com.tradelume.common.security.CurrentUserId;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping(path = "/trades/{id}/screenshot", version = "1")
class ScreenshotController {

	private final ScreenshotService screenshots;

	private final TradeTags tags;

	ScreenshotController(ScreenshotService screenshots, TradeTags tags) {
		this.tags = tags;
		this.screenshots = screenshots;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	TradeResponse upload(@CurrentUserId UUID userId, @PathVariable UUID id, @RequestPart MultipartFile file)
			throws IOException {
		Trade trade = this.screenshots.upload(userId, id, file.getBytes());
		return TradeResponse.of(trade, this.tags.of(userId, List.of(id)).getOrDefault(id, List.of()));
	}

	@GetMapping
	ResponseEntity<byte[]> get(@CurrentUserId UUID userId, @PathVariable UUID id) {
		ScreenshotService.Screenshot screenshot = this.screenshots.load(userId, id);
		return ResponseEntity.ok()
			.contentType(screenshot.type())
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline()
						.filename("screenshot." + (screenshot.type().equals(MediaType.IMAGE_PNG) ? "png" : "jpg"))
						.build()
						.toString())
			.body(screenshot.content());
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remove(@CurrentUserId UUID userId, @PathVariable UUID id) {
		this.screenshots.remove(userId, id);
	}

}
