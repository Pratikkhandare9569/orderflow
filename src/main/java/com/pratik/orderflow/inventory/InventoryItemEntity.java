package com.pratik.orderflow.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_items")
public class InventoryItemEntity {

    @Id
    @Column(length = 32)
    private String sku;

    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    protected InventoryItemEntity() {
        // required by JPA
    }

    public InventoryItemEntity(String sku, int availableQuantity) {
        if (availableQuantity < 0) {
            throw new IllegalArgumentException("availableQuantity must not be negative");
        }
        this.sku = sku;
        this.availableQuantity = availableQuantity;
    }

    /** Business rule: stock can never go below zero. */
    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
        if (quantity > availableQuantity) {
            throw new InsufficientStockException(sku, quantity, availableQuantity);
        }
        availableQuantity -= quantity;
    }

    public String getSku() {
        return sku;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }
}
