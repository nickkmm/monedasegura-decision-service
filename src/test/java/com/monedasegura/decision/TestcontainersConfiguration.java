package com.monedasegura.decision;

import java.util.List;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	// Same image as monedasegura-infra/docker-compose.yml
	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:16.6-alpine"));
	}

	// Same image as monedasegura-infra/docker-compose.yml
	@Bean
	@ServiceConnection(name = "redis")
	GenericContainer<?> redisContainer() {
		return new GenericContainer<>(DockerImageName.parse("redis:7.4.1-alpine")).withExposedPorts(6379);
	}

	// Same image and topic settings as monedasegura-infra/docker-compose.yml, where kafka-init creates the topic.
	// One broker for the whole test JVM, not a bean: a broker per cached context starved Docker, and Boot stops a
	// container bean when its context closes. Ryuk removes it when the JVM exits.
	private static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.0"))
		// Kafka 3.9.0 rejects the default 0.0.0.0 listeners (the unadvertised CONTROLLER one is advertised as is);
		// an empty host binds all interfaces too, as in docker-compose.yml.
		.withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094")
		.withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false");

	/** The shared test broker, started on first use. */
	public static synchronized String kafkaBootstrapServers() {
		if (!KAFKA.isRunning()) {
			KAFKA.start();
		}
		return KAFKA.getBootstrapServers();
	}

	@Bean
	KafkaConnectionDetails kafkaConnectionDetails() {
		List<String> servers = List.of(kafkaBootstrapServers());
		return () -> servers;
	}

	// Created by KafkaAdmin at startup; production code never creates topics.
	@Bean
	NewTopic decisionsTopic() {
		return new NewTopic("decisions", 3, (short) 1);
	}

}
