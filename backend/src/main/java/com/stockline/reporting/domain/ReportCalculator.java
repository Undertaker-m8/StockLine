package com.stockline.reporting.domain;

import com.stockline.reporting.domain.ReportPayload.Evolution;
import com.stockline.reporting.domain.ReportPayload.LowStock;
import com.stockline.reporting.domain.ReportPayload.TopProduct;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pure calculation, without database: rankings, evolution and new entrants. */
public final class ReportCalculator {

    static final int TOP_SIZE = 5;

    /** Best quantity first; ties are settled by revenue then SKU, so the ranking is always the same. */
    private static final Comparator<ProductSales> RANKING = Comparator
            .comparingLong(ProductSales::qty).reversed()
            .thenComparing(Comparator.comparingLong(ProductSales::revenueMinor).reversed())
            .thenComparing(ProductSales::sku);

    /** Sales of one product over a period. */
    public record ProductSales(long productId, String sku, String name, long qty, long revenueMinor, String currency) {
    }

    private ReportCalculator() {
    }

    public static ReportPayload compute(Period period, List<ProductSales> current, List<ProductSales> previous,
                                        Map<Long, Integer> stockoutDays, List<LowStock> lowStock) {
        List<ProductSales> top = top(current);
        List<ProductSales> previousTop = top(previous);
        Map<Long, ProductSales> currentById = current.stream()
                .collect(Collectors.toMap(ProductSales::productId, Function.identity()));
        Set<Long> previousTopIds = previousTop.stream().map(ProductSales::productId).collect(Collectors.toSet());

        List<Evolution> evolution = previousTop.stream().map(before -> {
            ProductSales now = currentById.get(before.productId());
            long qty = now == null ? 0 : now.qty();
            return new Evolution(before.sku(), before.name(), before.qty(), qty, changePct(before.qty(), qty),
                    stockoutDays.getOrDefault(before.productId(), 0));
        }).toList();
        List<TopProduct> newEntrants = top.stream()
                .filter(p -> !previousTopIds.contains(p.productId()))
                .map(ReportCalculator::toTopProduct).toList();

        return new ReportPayload(period.start(), period.end(),
                top.stream().map(ReportCalculator::toTopProduct).toList(), evolution, newEntrants, lowStock);
    }

    private static List<ProductSales> top(List<ProductSales> sales) {
        return sales.stream().sorted(RANKING).limit(TOP_SIZE).toList();
    }

    private static int changePct(long before, long now) {
        return BigDecimal.valueOf(now - before).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(before), 0, RoundingMode.HALF_UP).intValue();
    }

    private static TopProduct toTopProduct(ProductSales p) {
        return new TopProduct(p.sku(), p.name(), p.qty(), p.revenueMinor(), p.currency());
    }
}
