package com.pratik.orderflow.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class InventoryItemEntityTest {

    @Test
    void reserveReducesAvailableQuantity() {
        InventoryItemEntity item = new InventoryItemEntity("KB-001", 10);

        item.reserve(3);

        assertThat(item.getAvailableQuantity()).isEqualTo(7);
    }

    @Test
    void canReserveExactlyAllStock() {
        InventoryItemEntity item = new InventoryItemEntity("KB-001", 2);

        item.reserve(2);

        assertThat(item.getAvailableQuantity()).isZero();
    }

    @Test
    void rejectsReservationLargerThanStock() {
        InventoryItemEntity item = new InventoryItemEntity("KB-001", 2);

        assertThatThrownBy(() -> item.reserve(3)).isInstanceOf(InsufficientStockException.class);
        assertThat(item.getAvailableQuantity()).isEqualTo(2);
    }

    @Test
    void rejectsNonPositiveQuantity() {
        InventoryItemEntity item = new InventoryItemEntity("KB-001", 2);

        assertThatThrownBy(() -> item.reserve(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
