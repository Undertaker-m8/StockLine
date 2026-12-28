package com.stockline.reporting.service;

import com.stockline.common.api.ApiException;
import com.stockline.inventory.service.InventoryService;
import com.stockline.location.service.LocationService;
import com.stockline.reporting.domain.Period;
import com.stockline.reporting.domain.Report;
import com.stockline.reporting.domain.ReportCalculator;
import com.stockline.reporting.domain.ReportCalculator.ProductSales;
import com.stockline.reporting.domain.ReportPayload;
import com.stockline.reporting.repository.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class ReportService {

    private final ReportRepository reports;
    private final InventoryService inventory;
    private final LocationService locations;
    private final ReportProperties properties;
    private final Clock clock;

    ReportService(ReportRepository reports, InventoryService inventory, LocationService locations,
                  ReportProperties properties, Clock clock) {
        this.reports = reports;
        this.inventory = inventory;
        this.locations = locations;
        this.properties = properties;
        this.clock = clock;
    }

    /** {@code created} is false when the report already existed. */
    public record Generated(Report report, boolean created) {
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(properties.timezone()));
    }

    @Transactional(readOnly = true)
    public Report get(Period period, Long locationId) {
        return reports.find(period.type(), period.start(), locationId)
                .orElseThrow(() -> ApiException.notFound("Rapport", period.start()));
    }

    /** Builds and stores the report of a finished period; an existing report is returned unchanged. */
    @Transactional
    public Generated generate(Period period, Long locationId) {
        if (!period.end().isBefore(today())) {
            throw ApiException.rule("PERIOD_NOT_OVER", "La période n'est pas encore terminée");
        }
        if (locationId != null) {
            locations.get(locationId);
        }
        // Checked first because the calculation is useless in that case.
        var existing = reports.find(period.type(), period.start(), locationId);
        if (existing.isPresent()) {
            return new Generated(existing.get(), false);
        }
        period.start().datesUntil(period.end().plusDays(1)).forEach(this::snapshot);

        List<ReportPayload.LowStock> lowStock = inventory.lowStock(locationId).stream()
                .map(s -> new ReportPayload.LowStock(s.sku(), s.productName(), s.locationName(), s.quantity(),
                        s.reorderThreshold()))
                .toList();
        ReportPayload payload = ReportCalculator.compute(period, sales(period, locationId),
                sales(period.previous(), locationId),
                reports.stockoutDays(period.start(), period.end(), locationId), lowStock);

        boolean created = reports.save(period, locationId, payload, clock.instant());
        return new Generated(get(period, locationId), created);
    }

    /** Saves the stock of every product in every location at the end of the given day. */
    @Transactional
    public void snapshot(LocalDate day) {
        reports.snapshot(day, startOf(day.plusDays(1)));
    }

    private List<ProductSales> sales(Period period, Long locationId) {
        return reports.sales(startOf(period.start()), startOf(period.end().plusDays(1)), locationId);
    }

    private Instant startOf(LocalDate day) {
        return day.atStartOfDay(properties.timezone()).toInstant();
    }
}
