package com.stockline.reporting.domain;

import com.stockline.common.api.ApiException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

/** Reporting period; both dates are included. */
public record Period(PeriodType type, LocalDate start, LocalDate end) {

    public static Period week(LocalDate monday) {
        if (monday.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw ApiException.rule("INVALID_PERIOD", "Une semaine commence un lundi");
        }
        return new Period(PeriodType.WEEK, monday, monday.plusDays(6));
    }

    public static Period month(YearMonth month) {
        return new Period(PeriodType.MONTH, month.atDay(1), month.atEndOfMonth());
    }

    /** Last week that is entirely over. */
    public static Period lastWeek(LocalDate today) {
        return week(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1));
    }

    /** Last month that is entirely over. */
    public static Period lastMonth(LocalDate today) {
        return month(YearMonth.from(today).minusMonths(1));
    }

    public Period previous() {
        return type == PeriodType.WEEK ? week(start.minusWeeks(1)) : month(YearMonth.from(start).minusMonths(1));
    }
}
