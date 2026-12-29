package com.mangalago.model;

import java.util.List;

public record ComparisonResult(List<Option> options) {
    public record Option(Long id, String name, String startsAt, String endsAt, Double price) {
    }
}
