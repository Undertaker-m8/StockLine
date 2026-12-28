package com.stockline.sales.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import org.hibernate.annotations.SortNatural;

import java.time.Instant;
import java.util.SortedMap;
import java.util.TreeMap;

@Entity
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long locationId;
    private Long sellerId;
    private long totalMinor;
    private String idempotencyKey;
    private Instant createdAt;

    /** Lines by product id. */
    @ElementCollection
    @CollectionTable(name = "sale_line", joinColumns = @JoinColumn(name = "sale_id"))
    @MapKeyColumn(name = "product_id")
    @SortNatural
    private SortedMap<Long, SaleLine> lines = new TreeMap<>();

    protected Sale() {
    }

    public Sale(Long locationId, Long sellerId, String idempotencyKey, Instant createdAt,
                SortedMap<Long, SaleLine> lines) {
        this.locationId = locationId;
        this.sellerId = sellerId;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
        this.lines = new TreeMap<>(lines);
        this.totalMinor = lines.values().stream().mapToLong(SaleLine::totalMinor).reduce(0, Math::addExact);
    }

    public Long getId() {
        return id;
    }

    public Long getLocationId() {
        return locationId;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public long getTotalMinor() {
        return totalMinor;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public SortedMap<Long, SaleLine> getLines() {
        return lines;
    }
}
