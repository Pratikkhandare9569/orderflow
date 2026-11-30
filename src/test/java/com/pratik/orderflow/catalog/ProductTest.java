package com.pratik.orderflow.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Plain unit test: no Spring, no database - runs in milliseconds. */
class ProductTest {

    private static final UUID ID = UUID.randomUUID();

    @Test
    void createsValidProductAndTrimsName() {
        Product product = new Product(ID, "KB-001", "  Keyboard  ", new BigDecimal("79.99"));

        assertThat(product.sku()).isEqualTo("KB-001");
        assertThat(product.name()).isEqualTo("Keyboard");
        assertThat(product.price()).isEqualByComparingTo("79.99");
    }

    @Test
    void rejectsNullId() {
        assertThatThrownBy(() -> new Product(null, "KB-001", "Keyboard", BigDecimal.TEN))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("id");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"kb-001", "AB", "-KB001", "KB 001", "KB_001", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456"})
    void rejectsInvalidSku(String sku) {
        assertThatThrownBy(() -> new Product(ID, sku, "Keyboard", BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sku");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankName(String name) {
        assertThatThrownBy(() -> new Product(ID, "KB-001", name, BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    @Test
    void rejectsTooLongName() {
        assertThatThrownBy(() -> new Product(ID, "KB-001", "x".repeat(101), BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-0.01"})
    void rejectsNonPositivePrice(String price) {
        assertThatThrownBy(() -> new Product(ID, "KB-001", "Keyboard", new BigDecimal(price)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void rejectsMoreThanTwoDecimals() {
        assertThatThrownBy(() -> new Product(ID, "KB-001", "Keyboard", new BigDecimal("9.999")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("decimal");
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        Product a = new Product(ID, "KB-001", "Keyboard", new BigDecimal("10.00"));
        Product b = new Product(ID, "KB-001", "Keyboard", new BigDecimal("10.00"));

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    }
}
