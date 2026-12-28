package com.stockline.reporting.service;

import com.stockline.location.domain.Location;
import com.stockline.location.service.LocationService;
import com.stockline.reporting.domain.Period;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Scheduled tasks. The schedule and the time zone come from the configuration. */
@Component
@EnableScheduling
@EnableConfigurationProperties(ReportProperties.class)
public class ReportJobs {

    private static final Logger log = LoggerFactory.getLogger(ReportJobs.class);

    private final ReportService reports;
    private final ReportMailer mailer;
    private final LocationService locations;

    ReportJobs(ReportService reports, ReportMailer mailer, LocationService locations) {
        this.reports = reports;
        this.mailer = mailer;
        this.locations = locations;
    }

    @Scheduled(cron = "${stockline.reports.snapshot-cron}", zone = "${stockline.reports.timezone}")
    public void nightlySnapshot() {
        reports.snapshot(reports.today().minusDays(1));
    }

    @Scheduled(cron = "${stockline.reports.weekly-cron}", zone = "${stockline.reports.timezone}")
    public void weekly() {
        publish(Period.lastWeek(reports.today()));
    }

    @Scheduled(cron = "${stockline.reports.monthly-cron}", zone = "${stockline.reports.timezone}")
    public void monthly() {
        publish(Period.lastMonth(reports.today()));
    }

    private void publish(Period period) {
        publish(period, null, "tous les lieux");
        for (Location location : locations.listActive()) {
            publish(period, location.getId(), location.getName());
        }
    }

    /** A failure on one location (or on its e-mail) does not prevent the others. */
    private void publish(Period period, Long locationId, String locationName) {
        try {
            ReportService.Generated generated = reports.generate(period, locationId);
            if (generated.created()) {
                mailer.send(generated.report(), locationName);
            }
        } catch (RuntimeException e) {
            log.error("Report {} failed for {}", period, locationName, e);
        }
    }
}
