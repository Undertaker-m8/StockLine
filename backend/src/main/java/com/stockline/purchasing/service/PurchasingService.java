package com.stockline.purchasing.service;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.common.api.ApiException;
import com.stockline.common.config.StockTransaction;
import com.stockline.inventory.domain.MovementType;
import com.stockline.inventory.service.InventoryService;
import com.stockline.inventory.service.StockChange;
import com.stockline.inventory.service.StockReference;
import com.stockline.location.service.LocationService;
import com.stockline.purchasing.domain.PurchaseOrder;
import com.stockline.purchasing.domain.PurchaseOrderLine;
import com.stockline.purchasing.domain.Supplier;
import com.stockline.purchasing.repository.PurchaseOrderRepository;
import com.stockline.purchasing.repository.SupplierRepository;
import com.stockline.security.service.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PurchasingService {

    private final PurchaseOrderRepository orders;
    private final SupplierRepository suppliers;
    private final ProductService products;
    private final LocationService locations;
    private final InventoryService inventory;
    private final Clock clock;

    PurchasingService(PurchaseOrderRepository orders, SupplierRepository suppliers, ProductService products,
                      LocationService locations, InventoryService inventory, Clock clock) {
        this.orders = orders;
        this.suppliers = suppliers;
        this.products = products;
        this.locations = locations;
        this.inventory = inventory;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<Supplier> suppliers(Pageable pageable) {
        return suppliers.findAll(pageable);
    }

    @Transactional
    public Supplier createSupplier(String name, String contact) {
        return suppliers.save(new Supplier(name.strip(), contact));
    }

    @Transactional
    public PurchaseOrderView create(CurrentUser user, Long supplierId, Long locationId,
                                    Map<Long, PurchaseOrderLine> lines) {
        user.requireLocation(locationId);
        locations.requireActive(locationId);
        if (!suppliers.existsById(supplierId)) {
            throw ApiException.notFound("Fournisseur", supplierId);
        }
        products.requireActive(lines.keySet());
        return view(orders.save(new PurchaseOrder(supplierId, locationId, clock.instant(), lines)));
    }

    @Transactional
    public PurchaseOrderView send(CurrentUser user, Long id) {
        PurchaseOrder order = lock(user, id);
        order.send(clock.instant());
        return view(order);
    }

    @Transactional
    public PurchaseOrderView cancel(CurrentUser user, Long id) {
        PurchaseOrder order = lock(user, id);
        order.cancel();
        return view(order);
    }

    /** Each delivery, partial or not, creates one PURCHASE_RECEIPT movement per product. */
    @StockTransaction
    public PurchaseOrderView receive(CurrentUser user, Long id, Map<Long, Long> received) {
        PurchaseOrder order = lock(user, id);
        order.receive(received);
        List<StockChange> changes = received.entrySet().stream()
                .map(e -> new StockChange(e.getKey(), order.getLocationId(), MovementType.PURCHASE_RECEIPT,
                        e.getValue()))
                .toList();
        inventory.apply(changes, new StockReference("PURCHASE_ORDER", order.getId()), user);
        return view(order);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseOrderView> list(CurrentUser user, Long locationId, Pageable pageable) {
        Page<PurchaseOrder> page = orders.search(user.scope(locationId), pageable);
        Map<Long, PurchaseOrderView> views = views(page.getContent()).stream()
                .collect(Collectors.toMap(PurchaseOrderView::id, v -> v));
        return page.map(o -> views.get(o.getId()));
    }

    private PurchaseOrder lock(CurrentUser user, Long id) {
        PurchaseOrder order = orders.findForUpdate(id).orElseThrow(() -> ApiException.notFound("Commande", id));
        user.requireLocation(order.getLocationId());
        return order;
    }

    private PurchaseOrderView view(PurchaseOrder order) {
        return views(List.of(order)).getFirst();
    }

    private List<PurchaseOrderView> views(List<PurchaseOrder> page) {
        Set<Long> productIds = page.stream().flatMap(o -> o.getLines().keySet().stream()).collect(Collectors.toSet());
        Map<Long, Product> catalog = products.getAll(productIds);
        Map<Long, String> names = suppliers.findAllById(
                        page.stream().map(PurchaseOrder::getSupplierId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Supplier::getId, Supplier::getName));
        return page.stream().map(o -> new PurchaseOrderView(o.getId(), o.getSupplierId(),
                names.get(o.getSupplierId()), o.getLocationId(), o.getStatus(), o.getOrderedAt(),
                o.getLines().entrySet().stream().map(e -> {
                    Product p = catalog.get(e.getKey());
                    PurchaseOrderLine line = e.getValue();
                    return new PurchaseOrderView.Line(p.getId(), p.getSku(), p.getName(), line.getQuantityOrdered(),
                            line.getQuantityReceived(), line.getUnitCostMinor(), p.getCurrency());
                }).toList())).toList();
    }
}
