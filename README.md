# OrderFlow

An order-processing backend built with **Java 21** and **Spring Boot 4**. It shows the patterns
real order systems need: idempotent order creation, inventory reservation with row locking,
a transactional outbox, and asynchronous event processing with Kafka.

## Architecture

Modular monolith: one deployable app, split into feature modules. Each module is layered
(controller → service → repository).

```mermaid
flowchart LR
    C[Client] -->|POST /api/v1/orders<br/>Idempotency-Key| OC[OrderController]
    OC --> OS[OrderService]
    subgraph TX [One database transaction]
        OS --> PS[ProductService<br/>price lookup]
        OS --> IS[InventoryService<br/>SELECT ... FOR UPDATE]
        OS --> OR[(orders + order_lines)]
        OS --> OW[OutboxWriter]
        OW --> OB[(outbox_events)]
    end
    OB -.->|polled every 1s| PUB[OutboxPublisher]
    PUB -->|orderflow.order-events| K[(Kafka)]
    K --> CON[OrderEventsConsumer]
    CON --> NS[NotificationService<br/>dedupe by eventId]
```

| Module | Responsibility |
|---|---|
| `catalog` | Products. `Product` is an immutable record that validates SKU, name and price. |
| `inventory` | Stock levels. Reservation locks the row (`PESSIMISTIC_WRITE`) so stock never goes negative. |
| `order` | Order creation with `Idempotency-Key`, order lookup. |
| `outbox` | Writes events in the order's transaction; a scheduled relay publishes them to Kafka. |
| `notification` | Kafka consumer; idempotent via the `processed_events` table. |
| `common` | Error handling (RFC 9457 problem details), `Clock`, Kafka config. |

## Key design decisions

- **Idempotency.** Clients send an `Idempotency-Key` header. The key is stored with a SHA-256 hash
  of the request. A retry with the same key returns the original order (`200`, `Idempotent-Replayed: true`).
  The same key with a different body returns `422`. Concurrent retries are resolved by the
  `UNIQUE` constraint on `orders.idempotency_key`: the losing transaction rolls back, including its
  stock reservation.
- **Inventory locking.** Stock rows are read with `SELECT ... FOR UPDATE` inside the order
  transaction. SKUs are always locked in sorted order to avoid deadlocks.
- **Transactional outbox.** The order and its `OrderCreated` event are committed in the same
  transaction, so an order is never saved without its event (no dual-write problem). Publishing
  is at-least-once, and the consumer deduplicates by `eventId`.
- **Schema ownership.** Flyway migrations own the schema (`ddl-auto=none`). The SQL runs on both
  PostgreSQL and H2 (PostgreSQL mode).

## API

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/products` | List products |
| `GET` | `/api/v1/products/{sku}` | One product |
| `GET` | `/api/v1/inventory/{sku}` | Available stock |
| `POST` | `/api/v1/orders` | Create order (header `Idempotency-Key` required) |
| `GET` | `/api/v1/orders/{id}` | Get order |
| `GET` | `/actuator/health` | Health check |

Status codes: `201` created, `200` idempotent replay, `400` invalid request, `404` unknown
product or order, `409` insufficient stock, `422` idempotency key reused with a different body.

## Run it

**Quick start (H2 in-memory, no Docker, Kafka off):**

```bash
./mvnw spring-boot:run
```

**Full stack (PostgreSQL + Kafka):**

```bash
docker compose up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=docker
```

**Try it:**

```bash
curl -i -X POST localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-1" \
  -d '{"items":[{"sku":"KB-001","quantity":2},{"sku":"MS-001","quantity":1}]}'

# Same request again -> 200 with Idempotent-Replayed: true, stock not reduced twice
curl -s localhost:8080/api/v1/inventory/KB-001
```

## Tests

```bash
./mvnw test
```

- **Unit tests:** `Product` validation (parameterized), inventory rules, and the outbox publisher with Mockito.
- **Integration tests** (Spring context + H2): idempotent replay, key reuse rejection, rollback
  on insufficient stock, **concurrent buyers never oversell**, **concurrent retries create one order**,
  HTTP status codes via MockMvc, duplicate Kafka delivery handled once.

## Tech stack

Java 21 · Spring Boot 4.2 (Web MVC, Data JPA, Validation, Kafka, Actuator) · Hibernate ·
Flyway · PostgreSQL · H2 · Apache Kafka · JUnit 5 · AssertJ · Mockito · Docker Compose · GitHub Actions
