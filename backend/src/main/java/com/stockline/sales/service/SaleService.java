package com.stockline.sales.service;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.common.api.ApiException;
import com.stockline.sales.domain.Sale;
import com.stockline.sales.repository.SaleRepository;
import com.stockline.security.service.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class SaleService {

    private final SaleRepository sales;
    private final SaleRecorder recorder;
    private final ProductService products;
    private final TransactionTemplate transaction;

    SaleService(SaleRepository sales, SaleRecorder recorder, ProductService products,
                TransactionTemplate transaction) {
        this.sales = sales;
        this.recorder = recorder;
        this.products = products;
        this.transaction = transaction;
    }

    public record Line(Long productId, long quantity) {
    }

    /** {@code created} is false when the same request had already been recorded. */
    public record Result(SaleView sale, boolean created) {
    }

    /**
     * Records a sale once per idempotency key. Two identical requests may arrive at the same time:
     * the unique constraint lets only one through, and the other one returns the sale already created.
     */
    public Result record(CurrentUser user, Long locationId, String idempotencyKey, List<Line> requested) {
        user.requireLocation(locationId);
        SortedMap<Long, Long> quantities = new TreeMap<>();
        requested.forEach(line -> quantities.merge(line.productId(), line.quantity(), Math::addExact));

        Optional<SaleView> existing = findExisting(user, locationId, idempotencyKey, quantities);
        if (existing.isPresent()) {
            return new Result(existing.get(), false);
        }
        boolean created = true;
        try {
            recorder.record(user, locationId, idempotencyKey, quantities);
        } catch (DataIntegrityViolationException e) {
            created = false;
            if (findExisting(user, locationId, idempotencyKey, quantities).isEmpty()) {
                throw e;
            }
        }
        return new Result(findExisting(user, locationId, idempotencyKey, quantities).orElseThrow(), created);
    }

    private Optional<SaleView> findExisting(CurrentUser user, Long locationId, String key,
                                            SortedMap<Long, Long> quantities) {
        return transaction.execute(status -> sales.findByIdempotencyKey(key).map(sale -> {
            Map<Long, Long> recorded = sale.getLines().entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().quantity()));
            if (!sale.getSellerId().equals(user.id()) || !sale.getLocationId().equals(locationId)
                    || !recorded.equals(quantities)) {
                throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                        "Cette clé d'idempotence a déjà servi pour une autre vente");
            }
            return toViews(List.of(sale)).getFirst();
        }));
    }

    public Page<SaleView> list(CurrentUser user, Long locationId, Pageable pageable) {
        Long scope = user.scope(locationId);
        return transaction.execute(status -> {
            Page<Sale> page = sales.search(scope, pageable);
            Map<Long, SaleView> views = toViews(page.getContent()).stream()
                    .collect(Collectors.toMap(SaleView::id, v -> v));
            return page.map(sale -> views.get(sale.getId()));
        });
    }

    private List<SaleView> toViews(List<Sale> page) {
        Set<Long> ids = page.stream().flatMap(s -> s.getLines().keySet().stream()).collect(Collectors.toSet());
        Map<Long, Product> catalog = products.getAll(ids);
        return page.stream().map(sale -> new SaleView(
                sale.getId(), sale.getLocationId(), sale.getSellerId(), sale.getTotalMinor(),
                catalog.get(sale.getLines().firstKey()).getCurrency(), sale.getCreatedAt(),
                sale.getLines().entrySet().stream().map(e -> {
                    Product p = catalog.get(e.getKey());
                    return new SaleView.Line(p.getId(), p.getSku(), p.getName(), e.getValue().quantity(),
                            e.getValue().unitPriceMinor());
                }).toList())).toList();
    }
}
