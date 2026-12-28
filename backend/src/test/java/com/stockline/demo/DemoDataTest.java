package com.stockline.demo;

import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("demo")
class DemoDataTest extends IntegrationTest {

    @Autowired
    private DemoData demo;

    @Test
    void sampleDataRespectsTheStockRulesAndShowsAStockout() {
        jdbc.execute("TRUNCATE location, app_user, product CASCADE");

        demo.run(new DefaultApplicationArguments());

        assertJournalMatchesStock();
        assertThat(jdbc.queryForObject("""
                select count(*) from weekly_report, jsonb_array_elements(payload -> 'previousTopEvolution') e
                where period_type = 'WEEK' and location_id is null
                  and (e ->> 'stockoutDays')::int = 3 and (e ->> 'changePct')::int < 0
                """, Long.class)).isEqualTo(1);
    }
}
