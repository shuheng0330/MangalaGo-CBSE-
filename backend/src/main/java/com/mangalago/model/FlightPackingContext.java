package com.mangalago.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record FlightPackingContext(
        Long flightId, String flightNumber, LocalDateTime departureTime, BigDecimal cabinAllowanceKg) {
}
