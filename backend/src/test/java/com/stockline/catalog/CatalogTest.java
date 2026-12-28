package com.stockline.catalog;

import com.stockline.catalog.domain.Product;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogTest extends IntegrationTest {

    private static final String SCREW = """
            {"sku":"p-001","name":"Vis 5 x 60","category":"Visserie","unitPriceMinor":5000,"currency":"EUR",
             "reorderThreshold":10}
            """;

    @Test
    void adminCreatesAProductWithAUniqueSku() throws Exception {
        post(admin, "/api/products", SCREW).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("P-001"));
        post(admin, "/api/products", SCREW).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SKU_TAKEN"));
        post(manager, "/api/products", SCREW).andExpect(status().isForbidden());
    }

    @Test
    void invalidFieldsAreListed() throws Exception {
        post(admin, "/api/products", "{\"sku\":\"\",\"name\":\"x\",\"unitPriceMinor\":-1,\"currency\":\"EUR\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.sku").exists())
                .andExpect(jsonPath("$.details.unitPriceMinor").exists());
    }

    @Test
    void searchIsPaginatedAndCanHideDisabledProducts() throws Exception {
        product("A1", 100, 0);
        Product disabled = product("A2", 100, 0);
        product("B1", 100, 0);
        patch(admin, "/api/products/" + disabled.getId(), "{\"active\":false}").andExpect(status().isOk());

        get(seller, "/api/products?search=a&size=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        get(seller, "/api/products?search=a1").andExpect(jsonPath("$.totalElements").value(1));
        get(seller, "/api/products?active=true").andExpect(jsonPath("$.totalElements").value(2));
        get(seller, "/api/products").andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void locationsAreManagedByAdminOnly() throws Exception {
        String body = "{\"code\":\"s3\",\"name\":\"Magasin 3\",\"type\":\"STORE\"}";
        post(seller, "/api/locations", body).andExpect(status().isForbidden());
        post(admin, "/api/locations", body).andExpect(status().isCreated());
        get(seller, "/api/locations").andExpect(jsonPath("$.totalElements").value(4));
    }
}
