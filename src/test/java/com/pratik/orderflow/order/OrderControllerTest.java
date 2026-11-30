package com.pratik.orderflow.order;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pratik.orderflow.TestData;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Tests the HTTP layer end to end (JSON, headers, status codes) without starting a real server. */
@SpringBootTest
class OrderControllerTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    TestData testData;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void createsOrderThenReplaysItForSameKey() throws Exception {
        String sku = testData.newProduct("12.00", 10);
        String key = UUID.randomUUID().toString();
        String body = orderJson(sku, 2);

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/orders/")))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.totalAmount").value(24.00))
                .andExpect(jsonPath("$.lines[0].sku").value(sku));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"));
    }

    @Test
    void missingIdempotencyKeyIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson("KB-001", 1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidQuantityIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson("KB-001", 0)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void insufficientStockIsConflict() throws Exception {
        String sku = testData.newProduct("1.00", 1);

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(sku, 5)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(startsWith("Insufficient stock")));
    }

    @Test
    void unknownOrderIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/orders/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void seededProductsAreListed() throws Exception {
        mockMvc.perform(get("/api/v1/products/KB-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mechanical Keyboard"));
    }

    private static String orderJson(String sku, int quantity) {
        return """
                {"items": [{"sku": "%s", "quantity": %d}]}
                """.formatted(sku, quantity);
    }
}
