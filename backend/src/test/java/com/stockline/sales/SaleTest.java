package com.stockline.sales;

import com.stockline.catalog.domain.Product;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SaleTest extends IntegrationTest {

    private String sale(Long locationId, Object... productsAndQuantities) {
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < productsAndQuantities.length; i += 2) {
            lines.append(i == 0 ? "" : ",").append("{\"productId\":%d,\"quantity\":%d}".formatted(
                    ((Product) productsAndQuantities[i]).getId(), (Integer) productsAndQuantities[i + 1]));
        }
        return "{\"locationId\":%d,\"lines\":[%s]}".formatted(locationId, lines);
    }

    private long salesCount() {
        return jdbc.queryForObject("select count(*) from sale", Long.class);
    }

    @Test
    void saleWithSeveralLinesTakesStockOut() throws Exception {
        Product a = stocked("A", store, 10);
        Product b = stocked("B", store, 10);

        post(seller, "/api/sales", sale(store.getId(), b, 2, a, 3), "Idempotency-Key", "k1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalMinor").value(500))
                .andExpect(jsonPath("$.lines.length()").value(2));

        assertThat(stockOf(a, store)).isEqualTo(7);
        assertThat(stockOf(b, store)).isEqualTo(8);
        assertJournalMatchesStock();
        get(seller, "/api/sales").andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void saleIsRefusedEntirelyWhenOneLineLacksStock() throws Exception {
        Product a = stocked("A", store, 10);
        Product b = stocked("B", store, 1);

        post(seller, "/api/sales", sale(store.getId(), a, 3, b, 2), "Idempotency-Key", "k1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.details.available").value(1));

        assertThat(stockOf(a, store)).isEqualTo(10);
        assertThat(salesCount()).isZero();
        assertJournalMatchesStock();
    }

    @Test
    void sameRequestSentTwiceCreatesOneSale() throws Exception {
        Product a = stocked("A", store, 10);
        String body = sale(store.getId(), a, 1);

        post(seller, "/api/sales", body, "Idempotency-Key", "k1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
        post(seller, "/api/sales", body, "Idempotency-Key", "k1").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));

        assertThat(salesCount()).isEqualTo(1);
        assertThat(stockOf(a, store)).isEqualTo(9);

        post(seller, "/api/sales", sale(store.getId(), a, 2), "Idempotency-Key", "k1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        post(seller, "/api/sales", body).andExpect(status().isBadRequest());
    }

    @Test
    void sellerCannotSellElsewhere() throws Exception {
        Product a = stocked("A", otherStore, 10);
        post(seller, "/api/sales", sale(otherStore.getId(), a, 1), "Idempotency-Key", "k1")
                .andExpect(status().isForbidden());
        assertThat(stockOf(a, otherStore)).isEqualTo(10);
    }

    @Test
    void disabledProductCannotBeSoldButStaysInHistory() throws Exception {
        Product a = stocked("A", store, 10);
        products.update(a.getId(), null, null, null, null, false);

        post(seller, "/api/sales", sale(store.getId(), a, 1), "Idempotency-Key", "k1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRODUCT_INACTIVE"));
        get(manager, "/api/movements").andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void laterPriceChangeDoesNotAlterPastSales() throws Exception {
        Product a = stocked("A", store, 10);
        post(seller, "/api/sales", sale(store.getId(), a, 2), "Idempotency-Key", "k1");
        products.update(a.getId(), null, null, 999L, null, null);

        get(seller, "/api/sales").andExpect(jsonPath("$.content[0].totalMinor").value(200))
                .andExpect(jsonPath("$.content[0].lines[0].unitPriceMinor").value(100));
    }
}
