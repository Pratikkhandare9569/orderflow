package com.pratik.orderflow.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Event contract published to Kafka. eventId lets consumers detect duplicates. */
public record OrderCreatedEvent(
        UUID eventId,
        UUID orderId,
        BigDecimal totalAmount,
        List<Item> items,
        Instant occurredAt) {

    public record Item(String sku, int quantity) {
    }
}
