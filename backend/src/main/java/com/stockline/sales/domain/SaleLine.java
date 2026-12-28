package com.stockline.sales.domain;

import jakarta.persistence.Embeddable;

/** The unit price is copied: a later price change does not alter past sales. */
@Embeddable
public record SaleLine(long quantity, long unitPriceMinor) {

    public long totalMinor() {
        return Math.multiplyExact(quantity, unitPriceMinor);
    }
}
