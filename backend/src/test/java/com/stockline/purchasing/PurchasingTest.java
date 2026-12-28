package com.stockline.purchasing;

import com.stockline.catalog.domain.Product;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PurchasingTest extends IntegrationTest {

    private Product screw;

    @BeforeEach
    void order() throws Exception {
        screw = product("SCREW", 100, 0);
        post(warehouseManager, "/api/suppliers", "{\"name\":\"Grossiste\"}").andExpect(status().isCreated());
        post(warehouseManager, "/api/purchase-orders", """
                {"supplierId":1,"locationId":%d,"lines":[{"productId":%d,"quantity":10,"unitCostMinor":70}]}
                """.formatted(warehouse.getId(), screw.getId()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"));
    }

    private String received(long quantity) {
        return "{\"lines\":[{\"productId\":%d,\"quantity\":%d}]}".formatted(screw.getId(), quantity);
    }

    @Test
    void partialDeliveriesEachCreateAMovement() throws Exception {
        String receive = "/api/purchase-orders/1/receive";
        post(warehouseManager, receive, received(4)).andExpect(status().isConflict());
        post(warehouseManager, "/api/purchase-orders/1/send", null).andExpect(status().isOk());

        post(warehouseManager, receive, received(4)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIALLY_RECEIVED"));
        post(warehouseManager, receive, received(7)).andExpect(status().isUnprocessableContent());
        post(warehouseManager, receive, received(6)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"));
        post(warehouseManager, receive, received(1)).andExpect(status().isConflict());

        assertThat(stockOf(screw, warehouse)).isEqualTo(10);
        assertThat(jdbc.queryForList("select quantity_delta from stock_movement order by id", Long.class))
                .containsExactly(4L, 6L);
        assertJournalMatchesStock();
    }

    @Test
    void otherLocationsAndSellersHaveNoAccess() throws Exception {
        post(manager, "/api/purchase-orders/1/send", null).andExpect(status().isForbidden());
        get(manager, "/api/purchase-orders").andExpect(jsonPath("$.totalElements").value(0));
        get(seller, "/api/purchase-orders").andExpect(status().isForbidden());
    }

    @Test
    void cancelledOrderCannotBeReceived() throws Exception {
        post(warehouseManager, "/api/purchase-orders/1/cancel", null).andExpect(status().isOk());
        post(warehouseManager, "/api/purchase-orders/1/receive", received(1)).andExpect(status().isConflict());
    }
}
