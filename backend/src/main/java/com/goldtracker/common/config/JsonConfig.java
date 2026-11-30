package com.goldtracker.common.config;

import java.math.BigDecimal;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.StdSerializer;

/** Writes decimals as plain strings, so that clients never parse money into floating point by accident. */
@Configuration(proxyBeanMethods = false)
class JsonConfig {

	@Bean
	JsonMapperBuilderCustomizer decimalsAsStrings() {
		return (builder) -> builder.addModule(
				new SimpleModule("decimals-as-strings").addSerializer(BigDecimal.class, new PlainDecimalSerializer()));
	}

	private static final class PlainDecimalSerializer extends StdSerializer<BigDecimal> {

		private PlainDecimalSerializer() {
			super(BigDecimal.class);
		}

		@Override
		public void serialize(BigDecimal value, JsonGenerator generator, SerializationContext context) {
			generator.writeString(value.toPlainString());
		}

	}

}
