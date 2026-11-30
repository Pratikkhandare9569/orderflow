package com.pratik.orderflow.notification;

import com.pratik.orderflow.order.OrderCreatedEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Kafka consumer: reads OrderCreated events and hands them to NotificationService. */
@Component
@ConditionalOnProperty(name = "orderflow.kafka.enabled", havingValue = "true")
public class OrderEventsConsumer {

    private final NotificationService notificationService;
    private final JsonMapper jsonMapper;

    public OrderEventsConsumer(NotificationService notificationService, JsonMapper jsonMapper) {
        this.notificationService = notificationService;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "${orderflow.kafka.topic}", groupId = "orderflow-notifications")
    public void onOrderEvent(ConsumerRecord<String, String> record) {
        OrderCreatedEvent event = jsonMapper.readValue(record.value(), OrderCreatedEvent.class);
        notificationService.handleOrderCreated(event);
    }
}
