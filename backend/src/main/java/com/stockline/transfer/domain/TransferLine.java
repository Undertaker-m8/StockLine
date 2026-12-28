package com.stockline.transfer.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public class TransferLine {

    private long quantityRequested;
    private long quantityShipped;
    private long quantityReceived;

    protected TransferLine() {
    }

    TransferLine(long quantityRequested) {
        this.quantityRequested = quantityRequested;
    }

    void ship(long quantity) {
        quantityShipped = quantity;
    }

    void receive(long quantity) {
        quantityReceived = quantity;
    }

    public long getQuantityRequested() {
        return quantityRequested;
    }

    public long getQuantityShipped() {
        return quantityShipped;
    }

    public long getQuantityReceived() {
        return quantityReceived;
    }
}
