package com.stockline.purchasing.service;

import com.stockline.purchasing.domain.PurchaseOrderStatus;

import java.time.Instant;
import java.util.List;

public record PurchaseOrderView(Long id, Long supplierId, String supplierName, Long locationId,
                                PurchaseOrderStatus status, Instant orderedAt, List<Line> lines) {

    public record Line(Long productId, String sku, String productName, long quantityOrdered, long quantityReceived,
                       long unitCostMinor, String currency) {
    }
}
