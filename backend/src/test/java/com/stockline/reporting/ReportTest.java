package com.stockline.reporting;

import com.stockline.catalog.domain.Product;
import com.stockline.reporting.service.ReportJobs;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.hamcrest.Matchers.contains;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Two weeks of sales in store 1, computed by hand. Today is Monday 16 November 2026, 6 a.m. in Paris (UTC+1).
 * SCREW: 10 sold then 4, out of stock on Wednesday, Thursday and Friday. DRILL: 5 then 8. BELT: 0 then 6.
 */
class ReportTest extends IntegrationTest {

    private static final LocalDate WEEK = LocalDate.of(2026, 11, 9);
    private static final ZoneId ZONE = ZoneId.of("Europe/Paris");

    @MockitoBean private Clock clock;
    @MockitoBean private JavaMailSender mail;
    @Autowired private ReportJobs jobs;

    private Product screw;
    private Product drill;
    private Product belt;

    @BeforeEach
    void twoWeeksOfSales() {
        given(clock.instant()).willReturn(Instant.parse("2026-11-16T05:00:00Z"));
        given(clock.getZone()).willReturn(ZoneId.of("UTC"));
        given(clock.withZone(any())).willAnswer(call ->
                Clock.fixed(Instant.parse("2026-11-16T05:00:00Z"), call.getArgument(0)));
        clearInvocations(mail);

        screw = product("SCREW", 100, 20);
        drill = product("DRILL", 100, 0);
        belt = product("BELT", 100, 0);
        LocalDate before = WEEK.minusDays(10);
        move(screw, 14, "PURCHASE_RECEIPT", before, 8);
        move(drill, 50, "PURCHASE_RECEIPT", before, 8);
        move(belt, 50, "PURCHASE_RECEIPT", before, 8);

        sell(screw, 10, WEEK.minusDays(5), 10);
        sell(drill, 5, WEEK.minusDays(4), 10);

        sell(screw, 4, WEEK.plusDays(2), 10);            // Wednesday: nothing left
        move(screw, 15, "PURCHASE_RECEIPT", WEEK.plusDays(5), 8); // back on Saturday
        sell(drill, 7, WEEK, 0);                         // Monday 00:30, first hour of the week in Paris
        sell(drill, 1, WEEK.plusDays(6), 23);            // Sunday 23:30, last hour
        sell(belt, 6, WEEK.plusDays(1), 10);
        sell(belt, 9, WEEK.plusDays(7), 0);              // next week: must be ignored
    }

    private void move(Product product, long delta, String type, LocalDate day, int hour) {
        OffsetDateTime time = day.atTime(hour, 30).atZone(ZONE).toOffsetDateTime();
        jdbc.update("""
                insert into stock_level values (?, ?, greatest(?::bigint, 0), 0)
                on conflict (product_id, location_id) do update set quantity = stock_level.quantity + ?
                """, product.getId(), store.getId(), delta, delta);
        jdbc.update("""
                insert into stock_movement (product_id, location_id, type, quantity_delta, occurred_at)
                values (?, ?, ?, ?, ?)
                """, product.getId(), store.getId(), type, delta, time);
    }

    private void sell(Product product, long quantity, LocalDate day, int hour) {
        OffsetDateTime time = day.atTime(hour, 30).atZone(ZONE).toOffsetDateTime();
        Long sale = jdbc.queryForObject("""
                insert into sale (location_id, seller_id, total_minor, idempotency_key, created_at)
                values (?, ?, ?, gen_random_uuid()::text, ?) returning id
                """, Long.class, store.getId(), seller.id(), quantity * 100, time);
        jdbc.update("insert into sale_line values (?, ?, ?, 100)", sale, product.getId(), quantity);
        move(product, -quantity, "SALE", day, hour);
    }

    @Test
    void weeklyReportMatchesTheResultWrittenByHand() throws Exception {
        for (Long location : new Long[]{store.getId(), null}) {
            post(admin, "/api/reports/weekly/generate?weekStart=2026-11-09"
                    + (location == null ? "" : "&locationId=" + location), null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.payload.periodEnd").value("2026-11-15"))
                    .andExpect(jsonPath("$.payload.topProducts[*].sku").value(contains("DRILL", "BELT", "SCREW")))
                    .andExpect(jsonPath("$.payload.topProducts[*].qty").value(contains(8, 6, 4)))
                    .andExpect(jsonPath("$.payload.topProducts[0].revenueMinor").value(800))
                    .andExpect(jsonPath("$.payload.previousTopEvolution[*].sku").value(contains("SCREW", "DRILL")))
                    .andExpect(jsonPath("$.payload.previousTopEvolution[*].changePct").value(contains(-60, 60)))
                    .andExpect(jsonPath("$.payload.previousTopEvolution[*].stockoutDays").value(contains(3, 0)))
                    .andExpect(jsonPath("$.payload.newEntrants[*].sku").value(contains("BELT")))
                    .andExpect(jsonPath("$.payload.lowStock[*].sku").value(contains("SCREW")));
        }
    }

    @Test
    void storedReportNeverChanges() throws Exception {
        String generate = "/api/reports/weekly/generate?weekStart=2026-11-09";
        post(admin, generate, null).andExpect(jsonPath("$.payload.topProducts[0].qty").value(8));
        sell(drill, 5, WEEK.plusDays(3), 10);
        products.update(drill.getId(), "Nouveau nom", null, null, null, null);

        post(admin, generate, null).andExpect(jsonPath("$.payload.topProducts[0].qty").value(8))
                .andExpect(jsonPath("$.payload.topProducts[0].name").value("Produit DRILL"));
    }

    @Test
    void weekAndMonthStartingTheSameDayDoNotCollide() throws Exception {
        // 1 June 2026 is a Monday.
        post(admin, "/api/reports/weekly/generate?weekStart=2026-06-01", null).andExpect(status().isOk());
        post(admin, "/api/reports/monthly/generate?month=2026-06", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.periodEnd").value("2026-06-30"));
        get(admin, "/api/reports/weekly?weekStart=2026-06-01")
                .andExpect(jsonPath("$.payload.periodEnd").value("2026-06-07"));
    }

    @Test
    void scheduledJobGeneratesAndMailsEachReportOnce() throws Exception {
        jobs.weekly();

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, atLeastOnce()).send(sent.capture());
        assertThat(sent.getAllValues()).extracting(m -> m.getTo()[0])
                .containsExactlyInAnyOrder("admin@test.io", "wh@test.io", "manager@test.io");
        assertThat(sent.getAllValues().getFirst().getText())
                .contains("Produit SCREW : 10 -> 4 (-60 %), baisse probablement liée à une rupture de 3 jours");

        get(manager, "/api/reports/weekly").andExpect(status().isOk())
                .andExpect(jsonPath("$.locationId").value(store.getId()));

        clearInvocations(mail);
        jobs.weekly();
        verify(mail, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void mailFailureDoesNotLoseTheReports() throws Exception {
        willThrow(new MailSendException("down")).given(mail).send(any(SimpleMailMessage.class));
        jobs.weekly();
        assertThat(jdbc.queryForObject("select count(*) from weekly_report", Long.class)).isEqualTo(4);
    }

    @Test
    void accessAndPeriodsAreChecked() throws Exception {
        post(manager, "/api/reports/weekly/generate", null).andExpect(status().isForbidden());
        get(seller, "/api/reports/weekly").andExpect(status().isForbidden());
        get(manager, "/api/reports/weekly?locationId=" + otherStore.getId()).andExpect(status().isForbidden());
        get(admin, "/api/reports/weekly").andExpect(status().isNotFound());
        post(admin, "/api/reports/weekly/generate?weekStart=2026-11-16", null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PERIOD_NOT_OVER"));
    }
}
