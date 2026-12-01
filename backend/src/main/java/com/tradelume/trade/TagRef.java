package com.tradelume.trade;

import java.util.UUID;

public record TagRef(UUID id, TagType type, String name) {
}
