package com.stockline.purchasing.domain;

import com.stockline.common.api.ApiException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import org.hibernate.annotations.SortNatural;

import java.time.Instant;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

@Entity
public class PurchaseOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long supplierId;
    private Long locationId;

    @Enumerated(EnumType.STRING)
    private PurchaseOrderStatus status = PurchaseOrderStatus.DRAFT;

    private Instant orderedAt;

    /** Lines by product id. */
    @ElementCollection
    @CollectionTable(name = "purchase_order_line", joinColumns = @JoinColumn(name = "purchase_order_id"))
    @MapKeyColumn(name = "product_id")
    @SortNatural
    private SortedMap<Long, PurchaseOrderLine> lines = new TreeMap<>();

    protected PurchaseOrder() {
    }

    public PurchaseOrder(Long supplierId, Long locationId, Instant orderedAt, Map<Long, PurchaseOrderLine> lines) {
        this.supplierId = supplierId;
        this.locationId = locationId;
        this.orderedAt = orderedAt;
        this.lines.putAll(lines);
    }

    public void send(Instant now) {
        require(status == PurchaseOrderStatus.DRAFT, "envoyée");
        status = PurchaseOrderStatus.SENT;
        orderedAt = now;
    }

    public void cancel() {
        require(status == PurchaseOrderStatus.DRAFT || status == PurchaseOrderStatus.SENT, "annulée");
        status = PurchaseOrderStatus.CANCELLED;
    }

    /** Can be called several times, until everything ordered has arrived. */
    public void receive(Map<Long, Long> received) {
        require(status == PurchaseOrderStatus.SENT || status == PurchaseOrderStatus.PARTIALLY_RECEIVED, "reçue");
        received.forEach((productId, quantity) -> {
            PurchaseOrderLine line = lines.get(productId);
            if (line == null) {
                throw ApiException.rule("UNKNOWN_LINE", "Un produit ne fait pas partie de cette commande");
            }
            if (quantity > line.remaining()) {
                throw ApiException.rule("INVALID_QUANTITY", "La quantité reçue dépasse la quantité restante",
                        Map.of("productId", productId, "max", line.remaining()));
            }
            line.receive(quantity);
        });
        boolean complete = lines.values().stream().allMatch(l -> l.remaining() == 0);
        status = complete ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIALLY_RECEIVED;
    }

    private void require(boolean allowed, String action) {
        if (!allowed) {
            throw ApiException.conflict("INVALID_TRANSITION",
                    "Une commande " + status + " ne peut pas être " + action);
        }
    }

    public Long getId() {
        return id;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public Long getLocationId() {
        return locationId;
    }

    public PurchaseOrderStatus getStatus() {
        return status;
    }

    public Instant getOrderedAt() {
        return orderedAt;
    }

    public SortedMap<Long, PurchaseOrderLine> getLines() {
        return lines;
    }
}
