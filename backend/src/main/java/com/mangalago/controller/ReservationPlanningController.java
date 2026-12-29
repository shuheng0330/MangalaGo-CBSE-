package com.mangalago.controller;

import com.mangalago.model.BookedPeriod;
import com.mangalago.model.ComparisonResult;
import com.mangalago.model.ExpenseDetails;
import com.mangalago.model.ExpenseSyncResult;
import com.mangalago.model.FlightPackingContext;
import com.mangalago.model.RefundEstimate;
import com.mangalago.model.ReservationKey;
import com.mangalago.service.IReservationPlanning;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationPlanningController {
    private final IReservationPlanning reservationPlanning;

    @GetMapping("/trip/{tripId}/compare")
    public ComparisonResult compareReservations(@PathVariable Long tripId,
                                               @RequestParam ReservationKey.Type type,
                                               @RequestParam List<Long> ids) {
        List<ReservationKey> options = ids.stream()
            .map(id -> new ReservationKey(type, id))
            .toList();
        return reservationPlanning.compareReservations(tripId, options);
    }

    @GetMapping("/trip/{tripId}/booked-periods")
    public List<BookedPeriod> getBookedPeriods(
            @PathVariable Long tripId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return reservationPlanning.getBookedPeriods(tripId, from, to);
    }

    @GetMapping("/trip/{tripId}/flight-packing-context")
    public List<FlightPackingContext> getFlightPackingContext(@PathVariable Long tripId) {
        return reservationPlanning.getFlightPackingContext(tripId);
    }

    @GetMapping("/{type}/{id}/expense")
    public ResponseEntity<ExpenseSyncResult> findReservationExpense(@PathVariable ReservationKey.Type type,
                                                                       @PathVariable Long id) {
        return reservationPlanning.findReservationExpense(new ReservationKey(type, id))
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{type}/{id}/expense")
    public ExpenseSyncResult recordReservationExpense(@PathVariable ReservationKey.Type type,
                                                      @PathVariable Long id,
                                                      @Valid @RequestBody ExpenseDetails details) {
        return reservationPlanning.recordReservationExpense(new ReservationKey(type, id), details);
    }

    @GetMapping("/{type}/{id}/refund-estimate")
    public RefundEstimate estimateCancellationRefund(@PathVariable ReservationKey.Type type,
                                                     @PathVariable Long id,
                                                     @RequestParam BigDecimal feePercent) {
        return reservationPlanning.estimateCancellationRefund(new ReservationKey(type, id), feePercent);
    }
}
