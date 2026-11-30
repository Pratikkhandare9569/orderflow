-- Written to run on both PostgreSQL and H2 (PostgreSQL mode).

CREATE TABLE products (
    id    UUID          PRIMARY KEY,
    sku   VARCHAR(32)   NOT NULL UNIQUE,
    name  VARCHAR(100)  NOT NULL,
    price NUMERIC(12,2) NOT NULL CHECK (price > 0)
);

CREATE TABLE inventory_items (
    sku                VARCHAR(32) PRIMARY KEY REFERENCES products (sku),
    available_quantity INTEGER     NOT NULL CHECK (available_quantity >= 0)
);

CREATE TABLE orders (
    id              UUID                     PRIMARY KEY,
    idempotency_key VARCHAR(100)             NOT NULL UNIQUE,
    request_hash    VARCHAR(64)              NOT NULL,
    status          VARCHAR(20)              NOT NULL,
    total_amount    NUMERIC(12,2)            NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE order_lines (
    id         UUID          PRIMARY KEY,
    order_id   UUID          NOT NULL REFERENCES orders (id),
    sku        VARCHAR(32)   NOT NULL,
    quantity   INTEGER       NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(12,2) NOT NULL
);
CREATE INDEX idx_order_lines_order_id ON order_lines (order_id);

CREATE TABLE outbox_events (
    id             UUID                     PRIMARY KEY,
    aggregate_type VARCHAR(50)              NOT NULL,
    aggregate_id   VARCHAR(100)             NOT NULL,
    event_type     VARCHAR(100)             NOT NULL,
    payload        VARCHAR(4000)            NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at   TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_outbox_unpublished ON outbox_events (published_at, created_at);

CREATE TABLE processed_events (
    event_id     UUID                     PRIMARY KEY,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
