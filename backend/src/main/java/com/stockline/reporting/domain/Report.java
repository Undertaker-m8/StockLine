package com.stockline.reporting.domain;

import java.time.Instant;

/** Stored report; a null location means the whole company. */
public record Report(Long id, PeriodType periodType, Long locationId, Instant generatedAt, ReportPayload payload) {
}
