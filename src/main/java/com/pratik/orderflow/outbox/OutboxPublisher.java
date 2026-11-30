package com.pratik.orderflow.outbox;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads unpublished outbox rows and sends them to Kafka. Delivery is AT-LEAST-ONCE:
 * if the app crashes after Kafka accepted a message but before published_at is committed,
 * the message is sent again - consumers must therefore be idempotent.
 */
@Component
@ConditionalOnProperty(name = "orderflow.kafka.enabled", havingValue = "true")
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final long SEND_TIMEOUT_SECONDS = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;
    private final String topic;
    private final int batchSize;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           KafkaTemplate<String, String> kafkaTemplate,
                           Clock clock,
                           @Value("${orderflow.kafka.topic}") String topic,
                           @Value("${orderflow.outbox.batch-size}") int batchSize) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.topic = topic;
        this.batchSize = batchSize;
    }

    /** @return how many events were published in this run */
    @Transactional
    public int publishBatch() {
        List<OutboxEventEntity> batch = outboxEventRepository.lockUnpublishedBatch(batchSize);
        int published = 0;
        for (OutboxEventEntity event : batch) {
            try {
                // Key = order id: all events of one order go to the same partition, so they stay in order.
                kafkaTemplate.send(topic, event.getAggregateId(), event.getPayload())
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                event.markPublished(Instant.now(clock));
                published++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (ExecutionException | TimeoutException e) {
                // Stop here; this event and the rest stay unpublished and are retried next run.
                log.warn("Kafka send failed for outbox event {}, will retry: {}", event.getId(), e.getMessage());
                break;
            }
        }
        return published;
    }
}
