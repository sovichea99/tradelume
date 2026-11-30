package com.tradelume;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TradelumeApplication {

	public static void main(String[] args) {
		SpringApplication.run(TradelumeApplication.class, args);
	}

}
