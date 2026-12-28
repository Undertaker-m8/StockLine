package com.stockline.inventory.service;

/** Stock line ready to display. */
public record StockView(Long productId, String sku, String productName, Long locationId, String locationName,
                        long quantity, long reorderThreshold) {
}
