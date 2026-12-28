package com.stockline.inventory.service;

/** Operation that caused a movement, e.g. SALE 42. */
public record StockReference(String type, Long id) {

    public static final StockReference NONE = new StockReference(null, null);
}
