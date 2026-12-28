package com.stockline.reporting;

import com.stockline.common.api.ApiException;
import com.stockline.reporting.domain.Period;
import com.stockline.reporting.domain.ReportCalculator;
import com.stockline.reporting.domain.ReportCalculator.ProductSales;
import com.stockline.reporting.domain.ReportPayload;
import com.stockline.reporting.domain.ReportPayload.TopProduct;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportCalculatorTest {

    private static final Period WEEK = Period.week(LocalDate.of(2026, 11, 9));

    private static ProductSales sales(long id, long qty) {
        return new ProductSales(id, "P-" + id, "Produit " + id, qty, qty * 10, "EUR");
    }

    @Test
    void ranksComparesAndFindsNewEntrants() {
        List<ProductSales> previous = List.of(sales(1, 60), sales(2, 50), sales(3, 40), sales(4, 30), sales(5, 20),
                sales(6, 10));
        List<ProductSales> current = List.of(sales(1, 39), sales(2, 75), sales(3, 40), sales(4, 31), sales(6, 90));

        ReportPayload report = ReportCalculator.compute(WEEK, current, previous, Map.of(1L, 3), List.of());

        assertThat(report.topProducts()).extracting(TopProduct::sku)
                .containsExactly("P-6", "P-2", "P-3", "P-1", "P-4");
        assertThat(report.previousTopEvolution()).extracting(ReportPayload.Evolution::sku)
                .containsExactly("P-1", "P-2", "P-3", "P-4", "P-5");
        assertThat(report.previousTopEvolution()).extracting(ReportPayload.Evolution::changePct)
                .containsExactly(-35, 50, 0, 3, -100);
        assertThat(report.previousTopEvolution()).extracting(ReportPayload.Evolution::probablyDueToStockout)
                .containsExactly(true, false, false, false, false);
        assertThat(report.newEntrants()).extracting(TopProduct::sku).containsExactly("P-6");
    }

    @Test
    void periodWithoutSalesGivesAnEmptyReport() {
        ReportPayload report = ReportCalculator.compute(WEEK, List.of(), List.of(), Map.of(), List.of());
        assertThat(report.topProducts()).isEmpty();
        assertThat(report.previousTopEvolution()).isEmpty();
    }

    @Test
    void periodsAreCalendarWeeksAndMonths() {
        assertThat(Period.lastWeek(LocalDate.of(2026, 11, 16))).isEqualTo(WEEK);
        assertThat(Period.lastWeek(LocalDate.of(2026, 11, 22))).isEqualTo(WEEK);
        assertThat(Period.lastMonth(LocalDate.of(2026, 3, 1)).end()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(Period.lastMonth(LocalDate.of(2026, 3, 1)).previous().start()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThatThrownBy(() -> Period.week(LocalDate.of(2026, 11, 10))).isInstanceOf(ApiException.class);
    }
}
