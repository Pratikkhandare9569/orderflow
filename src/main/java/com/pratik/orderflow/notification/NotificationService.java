package com.pratik.orderflow.notification;

import com.pratik.orderflow.order.OrderCreatedEvent;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Idempotent consumer logic: handles each eventId at most once. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ProcessedEventRepository processedEventRepository;
    private final Clock clock;

    public NotificationService(ProcessedEventRepository processedEventRepository, Clock clock) {
        this.processedEventRepository = processedEventRepository;
        this.clock = clock;
    }

    /** @return true if handled now, false if it was a duplicate */
    @Transactional
    public boolean handleOrderCreated(OrderCreatedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Duplicate event {} ignored", event.eventId());
            return false;
        }
        processedEventRepository.save(new ProcessedEventEntity(event.eventId(), Instant.now(clock)));
        // A real system would send an e-mail here. The prototype logs instead.
        log.info("Order confirmation sent for order {} (total {})", event.orderId(), event.totalAmount());
        return true;
    }
}
