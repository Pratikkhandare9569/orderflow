package com.pratik.orderflow.inventory;

import com.pratik.orderflow.catalog.ProductNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;

    public InventoryService(InventoryItemRepository inventoryItemRepository) {
        this.inventoryItemRepository = inventoryItemRepository;
    }

    /**
     * Locks the stock row and reserves quantity. MANDATORY: must run inside the caller's
     * transaction, otherwise the lock would be released before the order is saved.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(String sku, int quantity) {
        InventoryItemEntity item = inventoryItemRepository.findBySkuForUpdate(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        item.reserve(quantity);
        // No save() call needed: the entity is managed, Hibernate flushes the change on commit.
    }

    @Transactional(readOnly = true)
    public InventoryResponse getAvailability(String sku) {
        return inventoryItemRepository.findById(sku)
                .map(item -> new InventoryResponse(item.getSku(), item.getAvailableQuantity()))
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }
}
