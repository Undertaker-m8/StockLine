package com.stockline.transfer.service;

import com.stockline.transfer.domain.TransferStatus;

import java.time.Instant;
import java.util.List;

public record TransferView(Long id, Long fromLocationId, Long toLocationId, TransferStatus status, Long requestedBy,
                           Long approvedBy, Instant createdAt, Instant shippedAt, Instant receivedAt,
                           List<Line> lines) {

    public record Line(Long productId, String sku, String productName, long quantityRequested, long quantityShipped,
                       long quantityReceived) {
    }
}
