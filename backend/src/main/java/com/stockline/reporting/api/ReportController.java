package com.stockline.reporting.api;

import com.stockline.reporting.domain.Period;
import com.stockline.reporting.domain.Report;
import com.stockline.reporting.service.ReportService;
import com.stockline.security.service.CurrentUser;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;

/** Without a period, the last finished one is used. Without a location, an ADMIN gets the whole company. */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
class ReportController {

    private final ReportService reports;

    ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/weekly")
    Report weekly(@AuthenticationPrincipal CurrentUser user,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                  @RequestParam(required = false) Long locationId) {
        return reports.get(week(weekStart), user.scope(locationId));
    }

    @GetMapping("/monthly")
    Report monthly(@AuthenticationPrincipal CurrentUser user,
                   @RequestParam(required = false) YearMonth month,
                   @RequestParam(required = false) Long locationId) {
        return reports.get(month(month), user.scope(locationId));
    }

    @PostMapping("/weekly/generate")
    @PreAuthorize("hasRole('ADMIN')")
    Report generateWeekly(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestParam(required = false) Long locationId) {
        return reports.generate(week(weekStart), locationId).report();
    }

    @PostMapping("/monthly/generate")
    @PreAuthorize("hasRole('ADMIN')")
    Report generateMonthly(@RequestParam(required = false) YearMonth month,
                           @RequestParam(required = false) Long locationId) {
        return reports.generate(month(month), locationId).report();
    }

    private Period week(LocalDate weekStart) {
        return weekStart == null ? Period.lastWeek(reports.today()) : Period.week(weekStart);
    }

    private Period month(YearMonth month) {
        return month == null ? Period.lastMonth(reports.today()) : Period.month(month);
    }
}
