package com.pratik.orderflow.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.pratik.orderflow.order.OrderCreatedEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class NotificationServiceTest {

    @Autowired
    NotificationService notificationService;

    @Autowired
    ProcessedEventRepository processedEventRepository;

    @Test
    void sameEventDeliveredTwiceIsHandledOnce() {
        OrderCreatedEvent event = new OrderCreatedEvent(
                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10.00"),
                List.of(new OrderCreatedEvent.Item("KB-001", 1)), Instant.now());

        boolean first = notificationService.handleOrderCreated(event);
        boolean redelivery = notificationService.handleOrderCreated(event);

        assertThat(first).isTrue();
        assertThat(redelivery).isFalse();
        assertThat(processedEventRepository.existsById(event.eventId())).isTrue();
    }
}
