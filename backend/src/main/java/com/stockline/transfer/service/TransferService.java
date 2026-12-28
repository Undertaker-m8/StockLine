package com.stockline.transfer.service;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.common.api.ApiException;
import com.stockline.common.config.StockTransaction;
import com.stockline.inventory.domain.MovementType;
import com.stockline.inventory.service.InventoryService;
import com.stockline.inventory.service.StockChange;
import com.stockline.inventory.service.StockReference;
import com.stockline.location.service.LocationService;
import com.stockline.security.service.CurrentUser;
import com.stockline.transfer.domain.Transfer;
import com.stockline.transfer.domain.TransferStatus;
import com.stockline.transfer.repository.TransferRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who does what: either location may request or cancel; the origin, which owns the stock,
 * approves, rejects and ships; the destination receives. An ADMIN can do everything.
 */
@Service
public class TransferService {

    private final TransferRepository transfers;
    private final ProductService products;
    private final LocationService locations;
    private final InventoryService inventory;
    private final Clock clock;

    TransferService(TransferRepository transfers, ProductService products, LocationService locations,
                    InventoryService inventory, Clock clock) {
        this.transfers = transfers;
        this.products = products;
        this.locations = locations;
        this.inventory = inventory;
        this.clock = clock;
    }

    @Transactional
    public TransferView request(CurrentUser user, Long from, Long to, Map<Long, Long> quantities) {
        if (from.equals(to)) {
            throw ApiException.rule("SAME_LOCATION", "L'origine et la destination doivent être différentes");
        }
        requireOneOf(user, from, to);
        locations.requireActive(from);
        locations.requireActive(to);
        products.requireActive(quantities.keySet());
        return view(transfers.save(new Transfer(from, to, user.id(), clock.instant(), quantities)));
    }

    @Transactional
    public TransferView approve(CurrentUser user, Long id) {
        Transfer transfer = lock(id);
        user.requireLocation(transfer.getFromLocationId());
        transfer.approve(user.id());
        return view(transfer);
    }

    @Transactional
    public TransferView reject(CurrentUser user, Long id) {
        Transfer transfer = lock(id);
        user.requireLocation(transfer.getFromLocationId());
        transfer.reject();
        return view(transfer);
    }

    @Transactional
    public TransferView cancel(CurrentUser user, Long id) {
        Transfer transfer = lock(id);
        requireOneOf(user, transfer.getFromLocationId(), transfer.getToLocationId());
        transfer.cancel();
        return view(transfer);
    }

    @StockTransaction
    public TransferView ship(CurrentUser user, Long id, Map<Long, Long> shipped) {
        Transfer transfer = lock(id);
        Long origin = transfer.getFromLocationId();
        user.requireLocation(origin);
        transfer.ship(shipped, clock.instant());

        List<StockChange> changes = new ArrayList<>();
        transfer.getLines().forEach((productId, line) -> {
            if (line.getQuantityShipped() > 0) {
                changes.add(new StockChange(productId, origin, MovementType.TRANSFER_OUT,
                        -line.getQuantityShipped()));
            }
        });
        inventory.apply(changes, reference(transfer), user);
        return view(transfer);
    }

    /**
     * The whole shipped quantity enters the destination, then what is missing leaves it as a LOSS.
     * The stock rises by the received quantity, the loss is visible, and the sum of movements
     * still equals the stock. See docs/decisions/0003.
     */
    @StockTransaction
    public TransferView receive(CurrentUser user, Long id, Map<Long, Long> received, String note) {
        Transfer transfer = lock(id);
        Long destination = transfer.getToLocationId();
        user.requireLocation(destination);
        transfer.receive(received, clock.instant());

        List<StockChange> changes = new ArrayList<>();
        transfer.getLines().forEach((productId, line) -> {
            long missing = line.getQuantityShipped() - line.getQuantityReceived();
            if (line.getQuantityShipped() > 0) {
                changes.add(new StockChange(productId, destination, MovementType.TRANSFER_IN,
                        line.getQuantityShipped()));
            }
            if (missing > 0) {
                changes.add(new StockChange(productId, destination, MovementType.LOSS, -missing,
                        lossNote(transfer, line.getQuantityShipped(), line.getQuantityReceived(), note)));
            }
        });
        inventory.apply(changes, reference(transfer), user);
        return view(transfer);
    }

    private static String lossNote(Transfer transfer, long shipped, long received, String note) {
        String text = "Écart sur le transfert n° %d : %d expédiés, %d reçus".formatted(transfer.getId(), shipped, received);
        return note == null || note.isBlank() ? text : text + ". " + note.strip();
    }

    @Transactional(readOnly = true)
    public Page<TransferView> list(CurrentUser user, Long locationId, TransferStatus status, Pageable pageable) {
        Page<Transfer> page = transfers.search(user.scope(locationId), status, pageable);
        Map<Long, Product> catalog = catalog(page.getContent());
        return page.map(t -> view(t, catalog));
    }

    private Transfer lock(Long id) {
        return transfers.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Transfert", id));
    }

    private static void requireOneOf(CurrentUser user, Long from, Long to) {
        if (!user.canAccess(from)) {
            user.requireLocation(to);
        }
    }

    private static StockReference reference(Transfer transfer) {
        return new StockReference("TRANSFER", transfer.getId());
    }

    private Map<Long, Product> catalog(List<Transfer> page) {
        Set<Long> ids = page.stream().flatMap(t -> t.getLines().keySet().stream()).collect(Collectors.toSet());
        return products.getAll(ids);
    }

    private TransferView view(Transfer transfer) {
        return view(transfer, catalog(List.of(transfer)));
    }

    private static TransferView view(Transfer t, Map<Long, Product> catalog) {
        return new TransferView(t.getId(), t.getFromLocationId(), t.getToLocationId(), t.getStatus(),
                t.getRequestedBy(), t.getApprovedBy(), t.getCreatedAt(), t.getShippedAt(), t.getReceivedAt(),
                t.getLines().entrySet().stream().map(e -> {
                    Product p = catalog.get(e.getKey());
                    return new TransferView.Line(p.getId(), p.getSku(), p.getName(),
                            e.getValue().getQuantityRequested(), e.getValue().getQuantityShipped(),
                            e.getValue().getQuantityReceived());
                }).toList());
    }
}
