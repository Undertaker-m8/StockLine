package com.stockline.transfer;

import com.stockline.catalog.domain.Product;
import com.stockline.inventory.domain.MovementType;
import com.stockline.security.domain.Role;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransferTest extends IntegrationTest {

    private Product screw;

    @BeforeEach
    void stock() {
        screw = stocked("SCREW", warehouse, 100);
    }

    /** The store asks the warehouse for 10 boxes. */
    private void request() throws Exception {
        post(manager, "/api/transfers", """
                {"fromLocationId":%d,"toLocationId":%d,"lines":[{"productId":%d,"quantity":10}]}
                """.formatted(warehouse.getId(), store.getId(), screw.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"));
    }

    private String lines(long quantity) {
        return "{\"lines\":[{\"productId\":%d,\"quantity\":%d}],\"note\":\"Carton abîmé\"}"
                .formatted(screw.getId(), quantity);
    }

    @Test
    void fullPathMovesStockAndRecordsTheGapAsALoss() throws Exception {
        request();
        patch(warehouseManager, "/api/transfers/1/approve", null).andExpect(status().isOk());
        assertThat(stockOf(screw, warehouse)).isEqualTo(100);

        patch(warehouseManager, "/api/transfers/1/ship", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].quantityShipped").value(10));
        assertThat(stockOf(screw, warehouse)).isEqualTo(90);
        assertThat(stockOf(screw, store)).isZero();

        patch(manager, "/api/transfers/1/receive", lines(8)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"));
        assertThat(stockOf(screw, store)).isEqualTo(8);
        assertJournalMatchesStock();

        assertThat(jdbc.queryForList("""
                select type || ' ' || quantity_delta from stock_movement where reference_type = 'TRANSFER' order by id
                """, String.class)).containsExactly("TRANSFER_OUT -10", "TRANSFER_IN 10", "LOSS -2");
        assertThat(jdbc.queryForObject("select note from stock_movement where type = 'LOSS'", String.class))
                .contains("10 expédiés, 8 reçus").contains("Carton abîmé");
    }

    @Test
    void stepsCannotBeSkippedNorRepeated() throws Exception {
        request();
        patch(warehouseManager, "/api/transfers/1/ship", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        patch(warehouseManager, "/api/transfers/1/approve", null).andExpect(status().isOk());
        patch(warehouseManager, "/api/transfers/1/ship", null).andExpect(status().isOk());
        patch(manager, "/api/transfers/1/cancel", null).andExpect(status().isConflict());
        patch(manager, "/api/transfers/1/receive", null).andExpect(status().isOk());
        patch(manager, "/api/transfers/1/receive", null).andExpect(status().isConflict());
        assertThat(stockOf(screw, store)).isEqualTo(10);
    }

    @Test
    void cannotShipOrReceiveMoreThanAllowed() throws Exception {
        request();
        patch(warehouseManager, "/api/transfers/1/approve", null);
        patch(warehouseManager, "/api/transfers/1/ship", lines(11)).andExpect(status().isUnprocessableContent());
        patch(warehouseManager, "/api/transfers/1/ship", lines(6)).andExpect(status().isOk());
        patch(manager, "/api/transfers/1/receive", lines(7)).andExpect(status().isUnprocessableContent());
        assertThat(stockOf(screw, warehouse)).isEqualTo(94);
        assertThat(stockOf(screw, store)).isZero();
    }

    @Test
    void shippingWithoutEnoughStockChangesNothing() throws Exception {
        request();
        patch(warehouseManager, "/api/transfers/1/approve", null);
        inventory.adjust(admin, warehouse.getId(), screw.getId(),
                MovementType.LOSS, -95, "Inondation");

        patch(warehouseManager, "/api/transfers/1/ship", null).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
        get(manager, "/api/transfers").andExpect(jsonPath("$.content[0].status").value("APPROVED"));
        assertThat(stockOf(screw, warehouse)).isEqualTo(5);
    }

    @Test
    void eachLocationOnlyDoesItsPart() throws Exception {
        request();
        patch(manager, "/api/transfers/1/approve", null).andExpect(status().isForbidden());
        patch(seller, "/api/transfers/1/approve", null).andExpect(status().isForbidden());
        patch(warehouseManager, "/api/transfers/1/approve", null).andExpect(status().isOk());
        patch(warehouseManager, "/api/transfers/1/ship", null).andExpect(status().isOk());
        patch(warehouseManager, "/api/transfers/1/receive", null).andExpect(status().isForbidden());

        var outsider = user("s2@test.io", Role.MANAGER, otherStore.getId());
        get(outsider, "/api/transfers").andExpect(jsonPath("$.totalElements").value(0));
        get(manager, "/api/transfers?status=SHIPPED").andExpect(jsonPath("$.totalElements").value(1));
    }
}
