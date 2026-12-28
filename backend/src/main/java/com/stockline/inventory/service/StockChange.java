package com.stockline.inventory.service;

import com.stockline.inventory.domain.MovementType;

/** Requested variation for one product in one location. */
public record StockChange(Long productId, Long locationId, MovementType type, long delta, String note) {

    public StockChange(Long productId, Long locationId, MovementType type, long delta) {
        this(productId, locationId, type, delta, null);
    }
}
