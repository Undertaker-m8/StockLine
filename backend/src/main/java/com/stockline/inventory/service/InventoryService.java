package com.stockline.inventory.service;

import com.stockline.catalog.service.ProductService;
import com.stockline.common.api.ApiException;
import com.stockline.common.config.StockTransaction;
import com.stockline.inventory.domain.MovementType;
import com.stockline.inventory.domain.StockLevel;
import com.stockline.inventory.domain.StockLevelId;
import com.stockline.inventory.domain.StockMovement;
import com.stockline.inventory.repository.StockLevelRepository;
import com.stockline.inventory.repository.StockMovementRepository;
import com.stockline.location.service.LocationService;
import com.stockline.security.service.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The only place where stock changes. Sales, transfers and purchases all go through {@link #apply}.
 */
@Service
public class InventoryService {

    private static final Instant BEGINNING = Instant.parse("1970-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("9999-01-01T00:00:00Z");

    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final ProductService products;
    private final LocationService locations;
    private final Clock clock;

    InventoryService(StockLevelRepository levels, StockMovementRepository movements, ProductService products,
                     LocationService locations, Clock clock) {
        this.levels = levels;
        this.movements = movements;
        this.products = products;
        this.locations = locations;
        this.clock = clock;
    }

    /**
     * Records the movements and updates the current stock in the caller's transaction (RM2):
     * if one line is refused, the whole operation is rolled back.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void apply(List<StockChange> changes, StockReference reference, CurrentUser actor) {
        Instant now = clock.instant();
        // Same order for everybody: two operations on the same products cannot block each other.
        // The sort is stable, so changes on one product keep the caller's order.
        List<StockChange> ordered = changes.stream()
                .sorted(Comparator.comparing(StockChange::productId).thenComparing(StockChange::locationId))
                .toList();
        for (StockChange change : ordered) {
            StockLevel level = loadLevel(change);
            if (!level.canApply(change.delta())) {
                throw insufficientStock(change, level.getQuantity());
            }
            level.apply(change.delta());
            movements.save(new StockMovement(change.productId(), change.locationId(), change.type(), change.delta(),
                    reference.type(), reference.id(), now, actor.id(), change.note()));
        }
    }

    private StockLevel loadLevel(StockChange change) {
        StockLevelId id = new StockLevelId(change.productId(), change.locationId());
        return levels.findById(id).orElseGet(() -> {
            if (change.delta() < 0) {
                throw insufficientStock(change, 0);
            }
            levels.createIfMissing(change.productId(), change.locationId());
            return levels.findById(id).orElseThrow();
        });
    }

    private static ApiException insufficientStock(StockChange change, long available) {
        return ApiException.rule("INSUFFICIENT_STOCK", "Stock insuffisant",
                Map.of("productId", change.productId(), "requested", -change.delta(), "available", available));
    }

    /** Manual correction after a stocktake, loss or customer return. The reason is mandatory (RM7). */
    @StockTransaction
    public void adjust(CurrentUser user, Long locationId, Long productId, MovementType type, long delta, String reason) {
        user.requireLocation(locationId);
        locations.get(locationId);
        products.get(productId);
        boolean valid = switch (type) {
            case ADJUSTMENT -> delta != 0;
            case LOSS -> delta < 0;
            case RETURN -> delta > 0;
            default -> false;
        };
        if (!valid) {
            throw ApiException.rule("INVALID_ADJUSTMENT",
                    "Type ou quantité incorrects : une perte est négative, un retour est positif");
        }
        if (reason == null || reason.isBlank()) {
            throw ApiException.rule("REASON_REQUIRED", "Le motif est obligatoire");
        }
        apply(List.of(new StockChange(productId, locationId, type, delta, reason.strip())), StockReference.NONE, user);
    }

    @Transactional(readOnly = true)
    public Page<StockView> stock(CurrentUser user, Long locationId, Long productId, String search,
                                 boolean lowOnly, Pageable pageable) {
        return levels.search(user.scope(locationId), productId, search == null ? "" : search.strip(), lowOnly,
                pageable);
    }

    /** Where the given products can be found, in every location: used to choose the origin of a transfer. */
    @Transactional(readOnly = true)
    public List<StockView> availability(Collection<Long> productIds) {
        return levels.availability(productIds);
    }

    /** Products under their threshold, for the reports; null means every location. */
    @Transactional(readOnly = true)
    public List<StockView> lowStock(Long locationId) {
        return levels.search(locationId, null, "", true, Pageable.unpaged()).getContent();
    }

    /** Period is [from, to[ ; a null bound means unlimited. */
    @Transactional(readOnly = true)
    public Page<MovementView> movements(CurrentUser user, Long productId, Long locationId, Instant from, Instant to,
                                        Pageable pageable) {
        return movements.search(productId, user.scope(locationId), from == null ? BEGINNING : from,
                to == null ? END : to, pageable);
    }
}
