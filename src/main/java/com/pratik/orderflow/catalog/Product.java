package com.pratik.orderflow.catalog;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Immutable domain view of a product. The compact constructor rejects invalid data,
 * so a Product object that exists is always valid.
 */
public record Product(UUID id, String sku, String name, BigDecimal price) {

    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9-]{2,31}$");
    private static final int MAX_NAME_LENGTH = 100;

    public Product {
        Objects.requireNonNull(id, "id must not be null");

        if (sku == null || !SKU_PATTERN.matcher(sku).matches()) {
            throw new IllegalArgumentException(
                    "sku must be 3-32 characters of A-Z, 0-9 or '-', starting with a letter or digit: " + sku);
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        name = name.strip();
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("name must be at most " + MAX_NAME_LENGTH + " characters");
        }

        Objects.requireNonNull(price, "price must not be null");
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive: " + price);
        }
        if (price.scale() > 2) {
            throw new IllegalArgumentException("price must have at most 2 decimal places: " + price);
        }
    }
}
