package com.pratik.orderflow.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API view of an order. Entities are never returned directly from controllers. */
public record OrderResponse(
        UUID id,
        OrderStatus status,
        BigDecimal totalAmount,
        Instant createdAt,
        List<Line> lines) {

    public record Line(String sku, int quantity, BigDecimal unitPrice) {
    }

    static OrderResponse from(OrderEntity order) {
        List<Line> lines = order.getLines().stream()
                .map(l -> new Line(l.getSku(), l.getQuantity(), l.getUnitPrice()))
                .toList();
        return new OrderResponse(order.getId(), order.getStatus(), order.getTotalAmount(), order.getCreatedAt(), lines);
    }
}
