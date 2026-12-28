package com.stockline.purchasing.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseOrderLine {

    private long quantityOrdered;
    private long quantityReceived;
    private long unitCostMinor;

    protected PurchaseOrderLine() {
    }

    public PurchaseOrderLine(long quantityOrdered, long unitCostMinor) {
        this.quantityOrdered = quantityOrdered;
        this.unitCostMinor = unitCostMinor;
    }

    void receive(long quantity) {
        quantityReceived += quantity;
    }

    public long remaining() {
        return quantityOrdered - quantityReceived;
    }

    public long getQuantityOrdered() {
        return quantityOrdered;
    }

    public long getQuantityReceived() {
        return quantityReceived;
    }

    public long getUnitCostMinor() {
        return unitCostMinor;
    }
}
