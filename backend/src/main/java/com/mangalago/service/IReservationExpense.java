package com.mangalago.service;

import com.mangalago.model.ExpenseSyncResult;
import com.mangalago.model.ReservationExpense;
import com.mangalago.model.ReservationKey;

import java.util.Optional;

public interface IReservationExpense {
    /** Records a booking cost once, keyed by trip ID, reservation type and reservation ID. */
    ExpenseSyncResult upsertReservationExpense(ReservationExpense expense);

    /** Reads the original receipt without recording or updating an expense. */
    Optional<ExpenseSyncResult> findReservationExpense(Long tripId, ReservationKey key);
}
