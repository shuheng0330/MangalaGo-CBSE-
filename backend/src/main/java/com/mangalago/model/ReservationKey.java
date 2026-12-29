package com.mangalago.model;

public record ReservationKey(Type type, Long id) {
    public enum Type {
        FLIGHT,
        HOTEL
    }
}
