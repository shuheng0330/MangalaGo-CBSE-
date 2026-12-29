package com.mangalago.model;

public enum ReservationStatus {
    PENDING,
    CONFIRMED,
    CANCELLED;

    public boolean canChangeTo(ReservationStatus next) {
        return this == next
            || this == PENDING && (next == CONFIRMED || next == CANCELLED)
            || this == CONFIRMED && next == CANCELLED;
    }
}
