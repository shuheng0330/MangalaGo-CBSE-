package com.mangalago.controller;

import com.mangalago.model.ComparisonResult;
import com.mangalago.model.RefundEstimate;
import com.mangalago.model.ReservationKey;
import com.mangalago.service.IReservationPlanning;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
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

    @GetMapping("/{type}/{id}/refund-estimate")
    public RefundEstimate estimateCancellationRefund(@PathVariable ReservationKey.Type type,
                                                     @PathVariable Long id,
                                                     @RequestParam BigDecimal feePercent) {
        return reservationPlanning.estimateCancellationRefund(new ReservationKey(type, id), feePercent);
    }
}
