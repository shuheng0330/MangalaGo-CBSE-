package com.mangalago.model;

import java.math.BigDecimal;
import java.util.List;

public record ExpenseSyncResult(
        String reference, boolean created, BigDecimal amount, Long payerMemberId, List<Share> shares, boolean demoMode) {
    public record Share(Long memberId, BigDecimal amount) {
    }
}
