package com.stockline.reporting.domain;

import java.time.LocalDate;
import java.util.List;

/** Frozen content of a report, stored as JSON. */
public record ReportPayload(LocalDate periodStart, LocalDate periodEnd, List<TopProduct> topProducts,
                            List<Evolution> previousTopEvolution, List<TopProduct> newEntrants,
                            List<LowStock> lowStock) {

    public record TopProduct(String sku, String name, long qty, long revenueMinor, String currency) {
    }

    /** {@code changePct} is negative when sales went down. */
    public record Evolution(String sku, String name, long prevQty, long currentQty, int changePct, int stockoutDays) {

        /** A drop during a stockout does not mean that demand went down. */
        public boolean probablyDueToStockout() {
            return changePct < 0 && stockoutDays > 0;
        }
    }

    public record LowStock(String sku, String name, String location, long quantity, long threshold) {
    }
}
