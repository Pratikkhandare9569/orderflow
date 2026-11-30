package com.pratik.orderflow;

import com.pratik.orderflow.catalog.ProductEntity;
import com.pratik.orderflow.catalog.ProductRepository;
import com.pratik.orderflow.inventory.InventoryItemEntity;
import com.pratik.orderflow.inventory.InventoryItemRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Creates a fresh product with its own SKU per test, so tests never share stock. */
@Component
public class TestData {

    private final ProductRepository productRepository;
    private final InventoryItemRepository inventoryItemRepository;

    public TestData(ProductRepository productRepository, InventoryItemRepository inventoryItemRepository) {
        this.productRepository = productRepository;
        this.inventoryItemRepository = inventoryItemRepository;
    }

    public String newProduct(String price, int stock) {
        String sku = "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        productRepository.save(new ProductEntity(UUID.randomUUID(), sku, "Test product " + sku, new BigDecimal(price)));
        inventoryItemRepository.save(new InventoryItemEntity(sku, stock));
        return sku;
    }

    public int stockOf(String sku) {
        return inventoryItemRepository.findById(sku).orElseThrow().getAvailableQuantity();
    }
}
