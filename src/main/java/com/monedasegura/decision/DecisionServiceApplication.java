package com.monedasegura.decision;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
// For decision.DecisionPublisher, which sends to Kafka off the request thread.
@EnableAsync
public class DecisionServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(DecisionServiceApplication.class, args);
	}

}
