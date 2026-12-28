package com.stockline.reporting.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

@ConfigurationProperties("stockline.reports")
public record ReportProperties(ZoneId timezone, String mailFrom) {
}
