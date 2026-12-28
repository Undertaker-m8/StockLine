package com.stockline.inventory.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public record StockLevelId(Long productId, Long locationId) {
}
