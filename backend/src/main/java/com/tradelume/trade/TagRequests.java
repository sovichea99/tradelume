package com.tradelume.trade;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class TagRequests {

	private TagRequests() {
	}

	record Create(@NotNull TagType type,
			@NotBlank @Size(max = 50) @Pattern(regexp = "\\P{Cntrl}*",
					message = "must not contain control characters") String name) {

		Create {
			name = (name != null) ? name.strip() : null;
		}

	}

	record Rename(@NotBlank @Size(max = 50) @Pattern(regexp = "\\P{Cntrl}*",
			message = "must not contain control characters") String name) {

		Rename {
			name = (name != null) ? name.strip() : null;
		}

	}

}
