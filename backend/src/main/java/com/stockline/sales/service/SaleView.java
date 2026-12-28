package com.stockline.sales.service;

import java.time.Instant;
import java.util.List;

public record SaleView(Long id, Long locationId, Long sellerId, long totalMinor, String currency, Instant createdAt,
                       List<Line> lines) {

    public record Line(Long productId, String sku, String productName, long quantity, long unitPriceMinor) {
    }
}
