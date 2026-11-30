package com.pratik.orderflow.order;

/** replayed = true when the Idempotency-Key was already used and the stored order is returned. */
public record PlaceOrderResult(OrderResponse order, boolean replayed) {
}
