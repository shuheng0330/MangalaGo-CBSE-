package com.mangalago.model;

import java.time.LocalDate;
import java.util.List;

public record CoverageResult(List<LocalDate> missingNights) {
}
