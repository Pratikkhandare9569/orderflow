package com.pratik.orderflow.outbox;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes an event into the outbox table in the CALLER's transaction. The business change and
 * the event are committed together, or neither is - no "saved but never published" gap.
 */
@Component
public class OutboxWriter {

    private final OutboxEventRepository outboxEventRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public OutboxWriter(OutboxEventRepository outboxEventRepository, JsonMapper jsonMapper, Clock clock) {
        this.outboxEventRepository = outboxEventRepository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(UUID eventId, String aggregateType, String aggregateId, String eventType, Object payload) {
        String json = jsonMapper.writeValueAsString(payload);
        outboxEventRepository.save(
                new OutboxEventEntity(eventId, aggregateType, aggregateId, eventType, json, Instant.now(clock)));
    }
}
