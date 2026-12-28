package com.stockline.transfer.domain;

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
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fromLocationId;
    private Long toLocationId;

    @Enumerated(EnumType.STRING)
    private TransferStatus status = TransferStatus.REQUESTED;

    private Long requestedBy;
    private Long approvedBy;
    private Instant shippedAt;
    private Instant receivedAt;
    private Instant createdAt;

    /** Lines by product id. */
    @ElementCollection
    @CollectionTable(name = "transfer_line", joinColumns = @JoinColumn(name = "transfer_id"))
    @MapKeyColumn(name = "product_id")
    @SortNatural
    private SortedMap<Long, TransferLine> lines = new TreeMap<>();

    protected Transfer() {
    }

    public Transfer(Long fromLocationId, Long toLocationId, Long requestedBy, Instant createdAt,
                    Map<Long, Long> quantities) {
        this.fromLocationId = fromLocationId;
        this.toLocationId = toLocationId;
        this.requestedBy = requestedBy;
        this.createdAt = createdAt;
        quantities.forEach((productId, quantity) -> lines.put(productId, new TransferLine(quantity)));
    }

    public void approve(Long userId) {
        moveTo(TransferStatus.APPROVED);
        approvedBy = userId;
    }

    public void reject() {
        moveTo(TransferStatus.REJECTED);
    }

    public void cancel() {
        moveTo(TransferStatus.CANCELLED);
    }

    /** A product missing from the map is shipped in the requested quantity. */
    public void ship(Map<Long, Long> shipped, Instant now) {
        moveTo(TransferStatus.SHIPPED);
        requireKnownProducts(shipped);
        lines.forEach((productId, line) -> {
            long quantity = shipped.getOrDefault(productId, line.getQuantityRequested());
            requireBetween(quantity, line.getQuantityRequested(), "expédiée", "demandée", productId);
            line.ship(quantity);
        });
        if (lines.values().stream().allMatch(l -> l.getQuantityShipped() == 0)) {
            throw ApiException.rule("NOTHING_SHIPPED", "Il faut expédier au moins un article");
        }
        shippedAt = now;
    }

    /** A product missing from the map is received in the shipped quantity. */
    public void receive(Map<Long, Long> received, Instant now) {
        moveTo(TransferStatus.RECEIVED);
        requireKnownProducts(received);
        lines.forEach((productId, line) -> {
            long quantity = received.getOrDefault(productId, line.getQuantityShipped());
            requireBetween(quantity, line.getQuantityShipped(), "reçue", "expédiée", productId);
            line.receive(quantity);
        });
        receivedAt = now;
    }

    private void moveTo(TransferStatus next) {
        if (!status.canBecome(next)) {
            throw ApiException.conflict("INVALID_TRANSITION",
                    "Un transfert " + status + " ne peut pas passer à " + next);
        }
        status = next;
    }

    private void requireKnownProducts(Map<Long, Long> quantities) {
        if (!lines.keySet().containsAll(quantities.keySet())) {
            throw ApiException.rule("UNKNOWN_LINE", "Un produit ne fait pas partie de ce transfert");
        }
    }

    private static void requireBetween(long quantity, long max, String name, String maxName, Long productId) {
        if (quantity < 0 || quantity > max) {
            throw ApiException.rule("INVALID_QUANTITY",
                    "La quantité " + name + " ne peut pas dépasser la quantité " + maxName,
                    Map.of("productId", productId, "max", max));
        }
    }

    public Long getId() {
        return id;
    }

    public Long getFromLocationId() {
        return fromLocationId;
    }

    public Long getToLocationId() {
        return toLocationId;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public Long getRequestedBy() {
        return requestedBy;
    }

    public Long getApprovedBy() {
        return approvedBy;
    }

    public Instant getShippedAt() {
        return shippedAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public SortedMap<Long, TransferLine> getLines() {
        return lines;
    }
}
