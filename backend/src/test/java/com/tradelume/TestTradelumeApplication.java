package com.tradelume;

import org.springframework.boot.SpringApplication;

public class TestTradelumeApplication {

	public static void main(String[] args) {
		SpringApplication.from(TradelumeApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
