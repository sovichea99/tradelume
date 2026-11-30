package com.goldtracker;

import org.springframework.boot.SpringApplication;

public class TestGoldTrackerApplication {

	public static void main(String[] args) {
		SpringApplication.from(GoldTrackerApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
