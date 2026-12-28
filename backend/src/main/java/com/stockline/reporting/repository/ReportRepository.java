package com.stockline.reporting.repository;

import com.stockline.reporting.domain.Period;
import com.stockline.reporting.domain.PeriodType;
import com.stockline.reporting.domain.Report;
import com.stockline.reporting.domain.ReportCalculator.ProductSales;
import com.stockline.reporting.domain.ReportPayload;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Aggregations and JSON storage: plain SQL is clearer than JPA here. */
@Repository
public class ReportRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    ReportRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Sales per product in [from, to[. */
    public List<ProductSales> sales(Instant from, Instant to, Long locationId) {
        return jdbc.sql("""
                        select p.id, p.sku, p.name, p.currency,
                               sum(l.quantity) qty, sum(l.quantity * l.unit_price_minor) revenue
                        from sale s
                        join sale_line l on l.sale_id = s.id
                        join product p on p.id = l.product_id
                        where s.created_at >= :from and s.created_at < :to
                          and (cast(:locationId as bigint) is null or s.location_id = :locationId)
                        group by p.id
                        """)
                .param("from", utc(from)).param("to", utc(to)).param("locationId", locationId)
                .query((rs, i) -> new ProductSales(rs.getLong("id"), rs.getString("sku"), rs.getString("name"),
                        rs.getLong("qty"), rs.getLong("revenue"), rs.getString("currency")))
                .list();
    }

    /**
     * Stock at the end of a day, rebuilt from the journal. The result does not depend on when the job
     * runs, so a missed night can be caught up later.
     */
    public void snapshot(LocalDate day, Instant endOfDay) {
        jdbc.sql("""
                        insert into stock_snapshot_daily (snapshot_date, product_id, location_id, quantity)
                        select :day, product_id, location_id, greatest(sum(quantity_delta), 0)
                        from stock_movement
                        where occurred_at < :endOfDay
                        group by product_id, location_id
                        on conflict do nothing
                        """)
                .param("day", day).param("endOfDay", utc(endOfDay)).update();
    }

    /**
     * Days that ended at zero, by product. For the whole company, a day counts when every STORE is empty:
     * what is left in a warehouse cannot be sold to a customer.
     */
    public Map<Long, Integer> stockoutDays(LocalDate start, LocalDate end, Long locationId) {
        Map<Long, Integer> days = new HashMap<>();
        jdbc.sql("""
                        select product_id, count(*) days
                        from (select s.product_id, s.snapshot_date
                              from stock_snapshot_daily s
                              join location l on l.id = s.location_id
                              where s.snapshot_date between :start and :end
                                and (s.location_id = :locationId
                                     or (cast(:locationId as bigint) is null and l.type = 'STORE'))
                              group by s.product_id, s.snapshot_date
                              having sum(s.quantity) = 0) empty_days
                        group by product_id
                        """)
                .param("start", start).param("end", end).param("locationId", locationId)
                .query(rs -> {
                    days.put(rs.getLong("product_id"), rs.getInt("days"));
                });
        return days;
    }

    /** Returns false when this report already exists: a stored report is never replaced. */
    public boolean save(Period period, Long locationId, ReportPayload payload, Instant now) {
        return jdbc.sql("""
                        insert into weekly_report
                            (period_type, period_start, period_end, location_id, payload, generated_at)
                        values (:type, :start, :end, :locationId, cast(:payload as jsonb), :now)
                        on conflict do nothing
                        """)
                .param("type", period.type().name()).param("start", period.start()).param("end", period.end())
                .param("locationId", locationId, java.sql.Types.BIGINT)
                .param("payload", json.writeValueAsString(payload)).param("now", utc(now))
                .update() == 1;
    }

    public Optional<Report> find(PeriodType type, LocalDate start, Long locationId) {
        return jdbc.sql("""
                        select * from weekly_report
                        where period_type = :type and period_start = :start
                          and location_id is not distinct from cast(:locationId as bigint)
                        """)
                .param("type", type.name()).param("start", start).param("locationId", locationId)
                .query(this::map).optional();
    }

    private Report map(ResultSet rs, int row) throws SQLException {
        return new Report(rs.getLong("id"), PeriodType.valueOf(rs.getString("period_type")),
                rs.getObject("location_id", Long.class), rs.getObject("generated_at", OffsetDateTime.class).toInstant(),
                json.readValue(rs.getString("payload"), ReportPayload.class));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
