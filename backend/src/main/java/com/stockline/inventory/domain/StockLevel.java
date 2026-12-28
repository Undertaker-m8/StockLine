package com.stockline.inventory.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Version;

/** Current quantity of a product in a location. Always equal to the sum of its movements. */
@Entity
public class StockLevel {

    @EmbeddedId
    private StockLevelId id;

    private long quantity;

    /** Optimistic lock: of two transactions changing the same row, the second one fails. */
    @Version
    private long version;

    protected StockLevel() {
    }

    public StockLevel(StockLevelId id, long quantity) {
        this.id = id;
        this.quantity = quantity;
    }

    public boolean canApply(long delta) {
        return Math.addExact(quantity, delta) >= 0;
    }

    public void apply(long delta) {
        if (!canApply(delta)) {
            throw new IllegalStateException("Stock can never be negative");
        }
        quantity = Math.addExact(quantity, delta);
    }

    public StockLevelId getId() {
        return id;
    }

    public long getQuantity() {
        return quantity;
    }
}
