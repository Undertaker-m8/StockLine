package com.stockline.inventory;

import com.stockline.catalog.domain.Product;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InventoryTest extends IntegrationTest {

    private String adjustment(Product product, Long locationId, String type, long delta, String reason) {
        return """
                {"locationId":%d,"productId":%d,"type":"%s","quantityDelta":%d,"reason":"%s"}
                """.formatted(locationId, product.getId(), type, delta, reason);
    }

    @Test
    void adjustmentChangesStockThroughAMovement() throws Exception {
        Product rice = stocked("RICE", store, 10);

        post(manager, "/api/adjustments", adjustment(rice, store.getId(), "LOSS", -3, "Sacs percés"))
                .andExpect(status().isCreated());

        assertThat(stockOf(rice, store)).isEqualTo(7);
        assertJournalMatchesStock();
        get(manager, "/api/movements?productId=" + rice.getId())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("LOSS"))
                .andExpect(jsonPath("$.content[0].note").value("Sacs percés"))
                .andExpect(jsonPath("$.content[0].actorEmail").value("manager@test.io"));
    }

    @Test
    void adjustmentNeedsAReasonAndACoherentSign() throws Exception {
        Product rice = stocked("RICE", store, 10);
        post(manager, "/api/adjustments", adjustment(rice, store.getId(), "ADJUSTMENT", -1, " "))
                .andExpect(status().isBadRequest());
        post(manager, "/api/adjustments", adjustment(rice, store.getId(), "LOSS", 1, "x"))
                .andExpect(status().isUnprocessableContent());
        post(manager, "/api/adjustments", adjustment(rice, store.getId(), "SALE", -1, "x"))
                .andExpect(status().isUnprocessableContent());
        post(manager, "/api/adjustments", adjustment(rice, store.getId(), "ADJUSTMENT", -11, "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
        assertThat(stockOf(rice, store)).isEqualTo(10);
    }

    @Test
    void usersOnlySeeTheirOwnLocation() throws Exception {
        stocked("A", store, 5);
        stocked("B", otherStore, 5);

        get(seller, "/api/stock").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].sku").value("A"));
        get(admin, "/api/stock").andExpect(jsonPath("$.totalElements").value(2));
        get(seller, "/api/stock?locationId=" + otherStore.getId()).andExpect(status().isForbidden());
        get(manager, "/api/movements?locationId=" + otherStore.getId()).andExpect(status().isForbidden());
        get(seller, "/api/movements").andExpect(status().isForbidden());
    }

    @Test
    void lowStockListsProductsUnderTheirThreshold() throws Exception {
        Product low = product("LOW", 100, 10);
        addStock(low, store, 9);
        Product atThreshold = product("OK", 100, 10);
        addStock(atThreshold, store, 10);

        get(seller, "/api/stock/low").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].sku").value("LOW"));
    }

    @Test
    void databaseRefusesNegativeStockAndRewritingHistory() {
        stocked("RICE", store, 1);
        assertThatThrownBy(() -> jdbc.update("update stock_level set quantity = -1"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update stock_movement set quantity_delta = 5"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("delete from stock_movement"))
                .isInstanceOf(DataAccessException.class);
    }
}
