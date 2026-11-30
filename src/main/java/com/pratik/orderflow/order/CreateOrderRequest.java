package com.pratik.orderflow.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** JSON body of POST /api/v1/orders, validated before it reaches the service. */
public record CreateOrderRequest(
        @NotEmpty @Size(max = 20) List<@Valid Item> items) {

    public record Item(
            @NotBlank @Size(max = 32) String sku,
            @Positive @Max(1000) int quantity) {
    }
}
