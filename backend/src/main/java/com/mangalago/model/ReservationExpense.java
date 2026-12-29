package com.mangalago.model;

import java.math.BigDecimal;
import java.util.List;

public record ReservationExpense(
        Long tripId, ReservationKey reservation, BigDecimal amount,
        Long payerMemberId, List<Long> splitMemberIds) {
}
