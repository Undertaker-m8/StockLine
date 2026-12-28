package com.stockline.common.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Product and quantity sent by the client. */
public record QuantityLine(@NotNull Long productId, @NotNull @PositiveOrZero Long quantity) {

    /** Quantities by product id; the same product twice is refused because the intent is unclear. */
    public static Map<Long, Long> toMap(List<QuantityLine> lines) {
        Map<Long, Long> quantities = new TreeMap<>();
        if (lines != null) {
            for (QuantityLine line : lines) {
                if (quantities.put(line.productId(), line.quantity()) != null) {
                    throw ApiException.rule("DUPLICATE_PRODUCT", "Un produit apparaît deux fois");
                }
            }
        }
        return quantities;
    }

    /** Same as {@link #toMap}, and every quantity must be at least 1. */
    public static Map<Long, Long> toPositiveMap(List<QuantityLine> lines) {
        Map<Long, Long> quantities = toMap(lines);
        if (quantities.isEmpty() || quantities.containsValue(0L)) {
            throw ApiException.rule("INVALID_QUANTITY", "Chaque quantité doit être supérieure à 0");
        }
        return quantities;
    }
}
