package com.pratik.orderflow.order;

import com.pratik.orderflow.catalog.Product;
import com.pratik.orderflow.catalog.ProductService;
import com.pratik.orderflow.inventory.InventoryService;
import com.pratik.orderflow.outbox.OutboxWriter;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductService productService;
    private final InventoryService inventoryService;
    private final OutboxWriter outboxWriter;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository,
                        ProductService productService,
                        InventoryService inventoryService,
                        OutboxWriter outboxWriter,
                        PlatformTransactionManager transactionManager,
                        Clock clock) {
        this.orderRepository = orderRepository;
        this.productService = productService;
        this.inventoryService = inventoryService;
        this.outboxWriter = outboxWriter;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /**
     * Idempotent order creation:
     * 1. Same key seen before -> return the stored order (or reject if the body differs).
     * 2. New key -> in ONE transaction: reserve stock, save order, write outbox event.
     * 3. Two requests with the same new key at the same time -> the UNIQUE constraint on
     *    orders.idempotency_key lets only one insert win; the loser's transaction is rolled
     *    back (including its stock reservation) and it returns the winner's order.
     */
    public PlaceOrderResult placeOrder(String idempotencyKey, CreateOrderRequest request) {
        SortedMap<String, Integer> items = mergeItemsBySku(request);
        String requestHash = RequestHasher.hash(items);

        Optional<PlaceOrderResult> existing = findExisting(idempotencyKey, requestHash);
        if (existing.isPresent()) {
            return existing.get();
        }

        try {
            return transactionTemplate.execute(status -> createOrder(idempotencyKey, requestHash, items));
        } catch (DataIntegrityViolationException e) {
            return findExisting(idempotencyKey, requestHash).orElseThrow(() -> e);
        }
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId) {
        return orderRepository.findWithLinesById(orderId)
                .map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private PlaceOrderResult createOrder(String idempotencyKey, String requestHash, SortedMap<String, Integer> items) {
        Instant now = Instant.now(clock);
        OrderEntity order = new OrderEntity(idempotencyKey, requestHash, now);

        // SKUs are processed in sorted order, so every transaction locks rows in the same
        // order. That prevents deadlocks between two orders containing the same products.
        for (Map.Entry<String, Integer> item : items.entrySet()) {
            Product product = productService.requireProduct(item.getKey());
            inventoryService.reserve(product.sku(), item.getValue());
            order.addLine(product.sku(), item.getValue(), product.price());
        }

        orderRepository.saveAndFlush(order);

        List<OrderCreatedEvent.Item> eventItems = order.getLines().stream()
                .map(l -> new OrderCreatedEvent.Item(l.getSku(), l.getQuantity()))
                .toList();
        UUID eventId = UUID.randomUUID();
        OrderCreatedEvent event = new OrderCreatedEvent(eventId, order.getId(), order.getTotalAmount(), eventItems, now);
        outboxWriter.append(eventId, "Order", order.getId().toString(), "OrderCreated", event);

        return new PlaceOrderResult(OrderResponse.from(order), false);
    }

    private Optional<PlaceOrderResult> findExisting(String idempotencyKey, String requestHash) {
        return transactionTemplate.execute(status -> orderRepository.findByIdempotencyKey(idempotencyKey)
                .map(order -> {
                    if (!order.getRequestHash().equals(requestHash)) {
                        throw new IdempotencyKeyReusedException(idempotencyKey);
                    }
                    return new PlaceOrderResult(OrderResponse.from(order), true);
                }));
    }

    /** [{KB-001,1},{KB-001,2}] becomes {KB-001=3}, sorted by SKU. */
    private static SortedMap<String, Integer> mergeItemsBySku(CreateOrderRequest request) {
        SortedMap<String, Integer> items = new TreeMap<>();
        for (CreateOrderRequest.Item item : request.items()) {
            items.merge(item.sku(), item.quantity(), Integer::sum);
        }
        return items;
    }
}
