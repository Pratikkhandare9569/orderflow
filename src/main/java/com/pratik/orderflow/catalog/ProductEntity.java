package com.pratik.orderflow.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/** JPA mapping of the products table. Validation is delegated to the Product record. */
@Entity
@Table(name = "products")
public class ProductEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String sku;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    protected ProductEntity() {
        // required by JPA
    }

    public ProductEntity(UUID id, String sku, String name, BigDecimal price) {
        Product valid = new Product(id, sku, name, price);
        this.id = valid.id();
        this.sku = valid.sku();
        this.name = valid.name();
        this.price = valid.price();
    }

    public Product toDomain() {
        return new Product(id, sku, name, price);
    }

    public UUID getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }
}
