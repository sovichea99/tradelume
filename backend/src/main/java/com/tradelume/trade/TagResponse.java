package com.tradelume.trade;

import java.util.UUID;

record TagResponse(UUID id, TagType type, String name, long tradeCount) {
}
