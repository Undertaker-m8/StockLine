package com.stockline.sales;

import com.stockline.catalog.domain.Product;
import com.stockline.common.api.ApiException;
import com.stockline.sales.service.SaleService;
import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

/** Proof that simultaneous sales never corrupt the stock. */
class SaleConcurrencyTest extends IntegrationTest {

    private static final int THREADS = 20;

    @Autowired
    private SaleService sales;

    /** Releases all threads at the same instant; returns "CREATED", "REPLAYED" or the error code of each. */
    private List<String> race(IntFunction<SaleService.Result> action) throws Exception {
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                int thread = i;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        return action.apply(thread).created() ? "CREATED" : "REPLAYED";
                    } catch (ApiException e) {
                        return e.code();
                    }
                }));
            }
            ready.await();
            start.countDown();
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    @RepeatedTest(5)
    void twentySellersFightForTheLastItem() throws Exception {
        Product last = stocked("LAST", store, 1);

        List<String> results = race(i ->
                sales.record(seller, store.getId(), "key-" + i, List.of(new SaleService.Line(last.getId(), 1))));

        assertThat(results).filteredOn("CREATED"::equals).hasSize(1);
        assertThat(results).filteredOn("INSUFFICIENT_STOCK"::equals).hasSize(19);
        assertThat(stockOf(last, store)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from sale", Long.class)).isEqualTo(1);
        assertJournalMatchesStock();
    }

    @Test
    void sameFormSentTwentyTimesAtOnceCreatesOneSale() throws Exception {
        Product screw = stocked("SCREW", store, 50);

        List<String> results = race(i ->
                sales.record(seller, store.getId(), "same-key", List.of(new SaleService.Line(screw.getId(), 2))));

        assertThat(results).filteredOn("CREATED"::equals).hasSize(1);
        assertThat(results).filteredOn("REPLAYED"::equals).hasSize(19);
        assertThat(stockOf(screw, store)).isEqualTo(48);
        assertJournalMatchesStock();
    }
}
