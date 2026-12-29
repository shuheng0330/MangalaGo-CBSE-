package com.mangalago.service;

import com.mangalago.model.BookedPeriod;
import com.mangalago.model.ComparisonResult;
import com.mangalago.model.CoverageResult;
import com.mangalago.model.ExpenseDetails;
import com.mangalago.model.ExpenseSyncResult;
import com.mangalago.model.Flight;
import com.mangalago.model.FlightPackingContext;
import com.mangalago.model.Hotel;
import com.mangalago.model.RefundEstimate;
import com.mangalago.model.ReservationKey;
import com.mangalago.model.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IReservationPlanning {
    Flight updateFlightStatus(Long id, ReservationStatus next);
    Hotel updateHotelStatus(Long id, ReservationStatus next);
    CoverageResult checkAccommodationCoverage(Long tripId);
    ComparisonResult compareReservations(Long tripId, List<ReservationKey> options);
    RefundEstimate estimateCancellationRefund(ReservationKey key, BigDecimal feePercent);

    /** Returns full confirmed flight periods overlapping the trip-local window [from, to). */
    List<BookedPeriod> getBookedPeriods(Long tripId, LocalDateTime from, LocalDateTime to);

    /** Returns confirmed flights in departure order. A null allowance means it is unknown. */
    List<FlightPackingContext> getFlightPackingContext(Long tripId);

    ExpenseSyncResult recordReservationExpense(ReservationKey key, ExpenseDetails details);
    Optional<ExpenseSyncResult> findReservationExpense(ReservationKey key);
}
