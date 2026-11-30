package com.pratik.orderflow.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Polls the outbox table every second. Kept separate from OutboxPublisher so @Transactional applies via the proxy. */
@Component
@ConditionalOnProperty(name = "orderflow.kafka.enabled", havingValue = "true")
public class OutboxRelayScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayScheduler.class);

    private final OutboxPublisher outboxPublisher;

    public OutboxRelayScheduler(OutboxPublisher outboxPublisher) {
        this.outboxPublisher = outboxPublisher;
    }

    @Scheduled(fixedDelayString = "${orderflow.outbox.poll-interval-ms}")
    public void relay() {
        int published = outboxPublisher.publishBatch();
        if (published > 0) {
            log.info("Published {} outbox event(s) to Kafka", published);
        }
    }
}
