package com.pratik.orderflow.order;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {

    /** @EntityGraph loads the order and its lines in one query (avoids the N+1 problem). */
    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findWithLinesById(UUID id);
}
