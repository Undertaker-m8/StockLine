package com.stockline.sales.service;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.common.api.ApiException;
import com.stockline.common.config.StockTransaction;
import com.stockline.inventory.domain.MovementType;
import com.stockline.inventory.service.InventoryService;
import com.stockline.inventory.service.StockChange;
import com.stockline.inventory.service.StockReference;
import com.stockline.location.service.LocationService;
import com.stockline.sales.domain.Sale;
import com.stockline.sales.domain.SaleLine;
import com.stockline.sales.repository.SaleRepository;
import com.stockline.security.service.CurrentUser;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/** Writes one sale in one transaction. Separate from SaleService so that the retry goes through the Spring proxy. */
@Component
class SaleRecorder {

    private final SaleRepository sales;
    private final ProductService products;
    private final LocationService locations;
    private final InventoryService inventory;
    private final Clock clock;

    SaleRecorder(SaleRepository sales, ProductService products, LocationService locations,
                 InventoryService inventory, Clock clock) {
        this.sales = sales;
        this.products = products;
        this.locations = locations;
        this.inventory = inventory;
        this.clock = clock;
    }

    @StockTransaction
    public void record(CurrentUser user, Long locationId, String idempotencyKey, SortedMap<Long, Long> quantities) {
        locations.requireActive(locationId);
        Map<Long, Product> catalog = products.requireActive(quantities.keySet());
        if (catalog.values().stream().map(Product::getCurrency).distinct().count() > 1) {
            throw ApiException.rule("MIXED_CURRENCIES", "Une vente ne peut pas mélanger plusieurs devises");
        }

        SortedMap<Long, SaleLine> lines = new TreeMap<>();
        quantities.forEach((productId, quantity) ->
                lines.put(productId, new SaleLine(quantity, catalog.get(productId).getUnitPriceMinor())));
        Sale sale = sales.saveAndFlush(new Sale(locationId, user.id(), idempotencyKey, clock.instant(), lines));

        List<StockChange> changes = quantities.entrySet().stream()
                .map(e -> new StockChange(e.getKey(), locationId, MovementType.SALE, -e.getValue()))
                .toList();
        inventory.apply(changes, new StockReference("SALE", sale.getId()), user);
    }
}
