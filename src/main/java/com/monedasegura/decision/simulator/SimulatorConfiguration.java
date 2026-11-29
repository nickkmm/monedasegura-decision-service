package com.monedasegura.decision.simulator;

import java.util.Random;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SimulatorConfiguration {

	// The only source of randomness of the simulator; tests replace it with a seeded one. Random is thread-safe.
	@Bean
	RandomGenerator simulatorRandom() {
		return new Random();
	}

}
