package com.stockline.catalog.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sku;
    private String name;
    private String category;

    /** Price in minor units (cents for EUR, francs for XAF), never a decimal. */
    private long unitPriceMinor;
    private String currency;
    private long reorderThreshold;
    private boolean active = true;

    protected Product() {
    }

    public Product(String sku, String name, String category, long unitPriceMinor, String currency,
                   long reorderThreshold) {
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.unitPriceMinor = unitPriceMinor;
        this.currency = currency;
        this.reorderThreshold = reorderThreshold;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public void setUnitPriceMinor(long unitPriceMinor) {
        this.unitPriceMinor = unitPriceMinor;
    }

    public void setReorderThreshold(long reorderThreshold) {
        this.reorderThreshold = reorderThreshold;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public long getUnitPriceMinor() {
        return unitPriceMinor;
    }

    public String getCurrency() {
        return currency;
    }

    public long getReorderThreshold() {
        return reorderThreshold;
    }

    public boolean isActive() {
        return active;
    }
}
