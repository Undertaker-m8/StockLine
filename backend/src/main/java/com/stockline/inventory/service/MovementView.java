package com.stockline.inventory.service;

import com.stockline.inventory.domain.MovementType;

import java.time.Instant;

/** Movement ready to display. */
public record MovementView(Long id, Long productId, String sku, String productName, Long locationId,
                           String locationName, MovementType type, long quantityDelta, String referenceType,
                           Long referenceId, Instant occurredAt, String actorEmail, String note) {
}
