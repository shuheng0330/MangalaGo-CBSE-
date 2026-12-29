package com.mangalago.model;

import java.time.LocalDateTime;

public record BookedPeriod(Long flightId, LocalDateTime start, LocalDateTime end) {
}
