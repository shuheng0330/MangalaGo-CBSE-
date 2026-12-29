package com.mangalago.model;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ExpenseDetails(
        @NotNull @Positive Long payerMemberId,
        @NotEmpty @Size(max = 100) List<@NotNull @Positive Long> splitMemberIds) {
}
