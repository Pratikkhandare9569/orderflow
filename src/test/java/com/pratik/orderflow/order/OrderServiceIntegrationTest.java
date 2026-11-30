package com.pratik.orderflow.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pratik.orderflow.TestData;
import com.pratik.orderflow.catalog.ProductNotFoundException;
import com.pratik.orderflow.inventory.InsufficientStockException;
import com.pratik.orderflow.outbox.OutboxEventEntity;
import com.pratik.orderflow.outbox.OutboxEventRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Full Spring context + H2 database. No @Transactional on the test class on purpose:
 * the service must commit for real, otherwise locking and rollback cannot be tested.
 */
@SpringBootTest
class OrderServiceIntegrationTest {

    @Autowired
    OrderService orderService;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    OutboxEventRepository outboxEventRepository;

    @Autowired
    TestData testData;

    @Test
    void placesOrderReservesStockAndWritesOutboxEvent() {
        String sku = testData.newProduct("10.50", 10);

        PlaceOrderResult result = orderService.placeOrder(newKey(), request(sku, 3));

        assertThat(result.replayed()).isFalse();
        assertThat(result.order().status()).isEqualTo(OrderStatus.CREATED);
        assertThat(result.order().totalAmount()).isEqualByComparingTo("31.50");
        assertThat(testData.stockOf(sku)).isEqualTo(7);
        assertThat(outboxEventsFor(result.order().id()))
                .singleElement()
                .satisfies(e -> {
                    assertThat(e.getEventType()).isEqualTo("OrderCreated");
                    assertThat(e.getPublishedAt()).isNull();
                    assertThat(e.getPayload()).contains(result.order().id().toString());
                });
    }

    @Test
    void sameKeyAndSameBodyReturnsSameOrderWithoutReservingTwice() {
        String sku = testData.newProduct("5.00", 10);
        String key = newKey();

        PlaceOrderResult first = orderService.placeOrder(key, request(sku, 2));
        PlaceOrderResult retry = orderService.placeOrder(key, request(sku, 2));

        assertThat(retry.replayed()).isTrue();
        assertThat(retry.order().id()).isEqualTo(first.order().id());
        assertThat(testData.stockOf(sku)).isEqualTo(8);
        assertThat(outboxEventsFor(first.order().id())).hasSize(1);
    }

    @Test
    void sameKeyWithDifferentBodyIsRejected() {
        String sku = testData.newProduct("5.00", 10);
        String key = newKey();
        orderService.placeOrder(key, request(sku, 1));

        assertThatThrownBy(() -> orderService.placeOrder(key, request(sku, 2)))
                .isInstanceOf(IdempotencyKeyReusedException.class);
        assertThat(testData.stockOf(sku)).isEqualTo(9);
    }

    @Test
    void insufficientStockRollsBackEverything() {
        String plenty = testData.newProduct("1.00", 100);
        String scarce = testData.newProduct("1.00", 1);
        String key = newKey();
        CreateOrderRequest request = new CreateOrderRequest(List.of(
                new CreateOrderRequest.Item(plenty, 5),
                new CreateOrderRequest.Item(scarce, 2)));

        assertThatThrownBy(() -> orderService.placeOrder(key, request))
                .isInstanceOf(InsufficientStockException.class);

        // The reservation of the first product was rolled back together with the failed one.
        assertThat(testData.stockOf(plenty)).isEqualTo(100);
        assertThat(testData.stockOf(scarce)).isEqualTo(1);
        assertThat(orderRepository.findByIdempotencyKey(key)).isEmpty();
    }

    @Test
    void unknownSkuIsRejected() {
        assertThatThrownBy(() -> orderService.placeOrder(newKey(), request("NO-SUCH-SKU", 1)))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void duplicateSkusInOneRequestAreMerged() {
        String sku = testData.newProduct("2.00", 10);
        CreateOrderRequest request = new CreateOrderRequest(List.of(
                new CreateOrderRequest.Item(sku, 1),
                new CreateOrderRequest.Item(sku, 2)));

        PlaceOrderResult result = orderService.placeOrder(newKey(), request);

        assertThat(result.order().lines()).singleElement()
                .satisfies(line -> assertThat(line.quantity()).isEqualTo(3));
        assertThat(testData.stockOf(sku)).isEqualTo(7);
    }

    @Test
    void concurrentOrdersNeverOversell() throws Exception {
        String sku = testData.newProduct("1.00", 5);
        int buyers = 8;

        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            tasks.add(() -> {
                try {
                    orderService.placeOrder(newKey(), request(sku, 1));
                    return true;
                } catch (InsufficientStockException e) {
                    return false;
                }
            });
        }

        List<Boolean> outcomes = runConcurrently(tasks);

        assertThat(outcomes.stream().filter(ok -> ok).count()).isEqualTo(5);
        assertThat(testData.stockOf(sku)).isZero();
    }

    @Test
    void concurrentRetriesWithSameKeyCreateExactlyOneOrder() throws Exception {
        String sku = testData.newProduct("1.00", 50);
        String key = newKey();

        List<Callable<UUID>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tasks.add(() -> orderService.placeOrder(key, request(sku, 2)).order().id());
        }

        Set<UUID> orderIds = Set.copyOf(runConcurrently(tasks));

        assertThat(orderIds).hasSize(1);
        assertThat(testData.stockOf(sku)).isEqualTo(48);
    }

    // ---------- helpers ----------

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private static CreateOrderRequest request(String sku, int quantity) {
        return new CreateOrderRequest(List.of(new CreateOrderRequest.Item(sku, quantity)));
    }

    private List<OutboxEventEntity> outboxEventsFor(UUID orderId) {
        return outboxEventRepository.findAll().stream()
                .filter(e -> e.getAggregateId().equals(orderId.toString()))
                .collect(Collectors.toList());
    }

    /** Starts all tasks at the same moment (latch) to maximise contention. */
    private static <T> List<T> runConcurrently(List<Callable<T>> tasks) throws InterruptedException, ExecutionException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch startSignal = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    startSignal.await();
                    return task.call();
                }));
            }
            startSignal.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
