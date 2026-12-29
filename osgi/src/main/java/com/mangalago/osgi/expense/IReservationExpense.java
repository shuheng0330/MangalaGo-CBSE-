package com.mangalago.osgi.expense;

import com.mangalago.osgi.reservation.IReservationPlanning.ReservationKey;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface IReservationExpense {
    /** Records the original receipt once, keyed by trip ID, reservation type and reservation ID. */
    ExpenseSyncResult upsertReservationExpense(ReservationExpense expense) throws SQLException;

    Optional<ExpenseSyncResult> findReservationExpense(long tripId, ReservationKey key) throws SQLException;

    record ReservationExpense(long tripId, ReservationKey reservation, BigDecimal amount,
                              long payerMemberId, List<Long> splitMemberIds) {
    }

    record ExpenseSyncResult(String reference, boolean created, BigDecimal amount, long payerMemberId,
                             List<Share> shares, boolean demoMode) {
        public record Share(long memberId, BigDecimal amount) {
        }
    }
}
