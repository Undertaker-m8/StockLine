package com.stockline.transfer.domain;

import java.util.Set;

/** State machine of a transfer (RM5). */
public enum TransferStatus {
    REQUESTED, APPROVED, SHIPPED, RECEIVED, REJECTED, CANCELLED;

    public boolean canBecome(TransferStatus next) {
        Set<TransferStatus> allowed = switch (this) {
            case REQUESTED -> Set.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED -> Set.of(SHIPPED, CANCELLED);
            case SHIPPED -> Set.of(RECEIVED);
            case RECEIVED, REJECTED, CANCELLED -> Set.of();
        };
        return allowed.contains(next);
    }
}
