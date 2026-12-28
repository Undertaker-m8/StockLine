package com.stockline.inventory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/** One line of the stock journal. Never updated nor deleted (also enforced by a database trigger). */
@Entity
@Immutable
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long productId;
    private Long locationId;

    @Enumerated(EnumType.STRING)
    private MovementType type;

    private long quantityDelta;
    private String referenceType;
    private Long referenceId;
    private Instant occurredAt;
    private Long actorId;
    private String note;

    protected StockMovement() {
    }

    public StockMovement(Long productId, Long locationId, MovementType type, long quantityDelta,
                         String referenceType, Long referenceId, Instant occurredAt, Long actorId, String note) {
        this.productId = productId;
        this.locationId = locationId;
        this.type = type;
        this.quantityDelta = quantityDelta;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.occurredAt = occurredAt;
        this.actorId = actorId;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getLocationId() {
        return locationId;
    }

    public MovementType getType() {
        return type;
    }

    public long getQuantityDelta() {
        return quantityDelta;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public Long getReferenceId() {
        return referenceId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getNote() {
        return note;
    }
}
