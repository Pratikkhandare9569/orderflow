package com.pratik.orderflow.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

/** Unit test with Mockito: no Kafka, no database. Repository and KafkaTemplate are fakes. */
@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final String TOPIC = "orders";

    @Mock
    OutboxEventRepository repository;

    @Mock
    KafkaTemplate<String, String> kafkaTemplate;

    OutboxPublisher publisher;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        publisher = new OutboxPublisher(repository, kafkaTemplate, fixedClock, TOPIC, 50);
    }

    @Test
    void marksEventsPublishedAfterKafkaAcknowledges() {
        OutboxEventEntity first = event("order-1");
        OutboxEventEntity second = event("order-2");
        when(repository.lockUnpublishedBatch(50)).thenReturn(List.of(first, second));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));

        int published = publisher.publishBatch();

        assertThat(published).isEqualTo(2);
        assertThat(first.getPublishedAt()).isEqualTo(NOW);
        assertThat(second.getPublishedAt()).isEqualTo(NOW);
        verify(kafkaTemplate).send(TOPIC, "order-1", "{}");
    }

    @Test
    void leavesEventUnpublishedWhenKafkaFails() {
        OutboxEventEntity first = event("order-1");
        OutboxEventEntity second = event("order-2");
        when(repository.lockUnpublishedBatch(50)).thenReturn(List.of(first, second));
        when(kafkaTemplate.send(TOPIC, "order-1", "{}"))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        int published = publisher.publishBatch();

        assertThat(published).isZero();
        assertThat(first.getPublishedAt()).isNull();
        assertThat(second.getPublishedAt()).isNull();
        // Stops at the first failure so events are not sent out of order.
        verify(kafkaTemplate, never()).send(TOPIC, "order-2", "{}");
    }

    private static OutboxEventEntity event(String aggregateId) {
        return new OutboxEventEntity(UUID.randomUUID(), "Order", aggregateId, "OrderCreated", "{}", NOW);
    }
}
