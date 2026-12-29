package com.mangalago.service;

import com.mangalago.model.ComparisonResult;
import com.mangalago.model.CoverageResult;
import com.mangalago.model.Flight;
import com.mangalago.model.Hotel;
import com.mangalago.model.RefundEstimate;
import com.mangalago.model.ReservationKey;
import com.mangalago.model.ReservationStatus;

import java.math.BigDecimal;
import java.util.List;

public interface IReservationPlanning {
    Flight updateFlightStatus(Long id, ReservationStatus next);
    Hotel updateHotelStatus(Long id, ReservationStatus next);
    CoverageResult checkAccommodationCoverage(Long tripId);
    ComparisonResult compareReservations(Long tripId, List<ReservationKey> options);
    RefundEstimate estimateCancellationRefund(ReservationKey key, BigDecimal feePercent);
}
