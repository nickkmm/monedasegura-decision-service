package com.monedasegura.decision.decision;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;

/** Reads the {@code decisions} topic of a test broker, and waits for asynchronous effects with a bounded poll. */
final class DecisionTopic {

	static final Duration TIMEOUT = Duration.ofSeconds(30);

	private DecisionTopic() {
	}

	/**
	 * The records with {@code key}, read from the start of every partition: polls until there are at least
	 * {@code expected} of them (or {@link #TIMEOUT}), then reads the rest of the topic so that extra ones show up.
	 */
	static List<ConsumerRecord<String, String>> records(String bootstrapServers, String key, int expected) {
		Map<String, Object> config = Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
				ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
				ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		List<ConsumerRecord<String, String>> found = new ArrayList<>();
		try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
			Instant deadline = Instant.now().plus(TIMEOUT);
			List<TopicPartition> partitions = List.of();
			// Right after the topic is created its metadata can still be empty.
			while (partitions.isEmpty() && Instant.now().isBefore(deadline)) {
				partitions = consumer.partitionsFor(DecisionPublisher.TOPIC)
					.stream()
					.map(info -> new TopicPartition(info.topic(), info.partition()))
					.toList();
			}
			consumer.assign(partitions);
			consumer.seekToBeginning(partitions);
			while (Instant.now().isBefore(deadline)) {
				for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(200))) {
					if (key.equals(record.key())) {
						found.add(record);
					}
				}
				if (found.size() >= expected && atEnd(consumer, partitions)) {
					break;
				}
			}
		}
		return found;
	}

	/** Whether the consumer group has committed every record written so far to the topic. */
	static boolean consumed(String bootstrapServers, String groupId) {
		try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers))) {
			Map<TopicPartition, OffsetAndMetadata> committed = admin.listConsumerGroupOffsets(groupId)
				.partitionsToOffsetAndMetadata()
				.get();
			Map<TopicPartition, OffsetSpec> latest = admin.describeTopics(List.of(DecisionPublisher.TOPIC))
				.allTopicNames()
				.get()
				.get(DecisionPublisher.TOPIC)
				.partitions()
				.stream()
				.collect(Collectors.toMap(p -> new TopicPartition(DecisionPublisher.TOPIC, p.partition()),
						p -> OffsetSpec.latest()));
			return admin.listOffsets(latest).all().get().entrySet().stream().allMatch(end -> {
				OffsetAndMetadata offset = committed.get(end.getKey());
				long position = (offset != null) ? offset.offset() : 0;
				return position >= end.getValue().offset();
			});
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** Polls {@code condition} every 200 ms until it holds or {@link #TIMEOUT} passes, and returns its last value. */
	static boolean await(BooleanSupplier condition) {
		Instant deadline = Instant.now().plus(TIMEOUT);
		while (!condition.getAsBoolean()) {
			if (Instant.now().isAfter(deadline)) {
				return false;
			}
			try {
				Thread.sleep(200);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				return false;
			}
		}
		return true;
	}

	private static boolean atEnd(KafkaConsumer<String, String> consumer, List<TopicPartition> partitions) {
		Map<TopicPartition, Long> ends = consumer.endOffsets(partitions);
		return partitions.stream().allMatch(partition -> consumer.position(partition) >= ends.get(partition));
	}

}
