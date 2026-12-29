package com.mangalago.service;

import com.mangalago.model.CoverageResult;
import com.mangalago.model.Flight;
import com.mangalago.model.Hotel;
import com.mangalago.model.ReservationStatus;
import com.mangalago.model.TripDates;
import com.mangalago.repository.FlightRepository;
import com.mangalago.repository.HotelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReservationPlanningServiceImpl implements IReservationPlanning {
    private final FlightRepository flightRepository;
    private final HotelRepository hotelRepository;
    private final ITripQuery tripQuery;

    @Override
    @Transactional
    public Flight updateFlightStatus(Long id, ReservationStatus next) {
        Flight flight = flightRepository.findForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found."));
        checkTransition(flight.getReservationStatus(), next);
        flight.setReservationStatus(next);
        return flight;
    }

    @Override
    @Transactional
    public Hotel updateHotelStatus(Long id, ReservationStatus next) {
        Hotel hotel = hotelRepository.findForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hotel not found."));
        checkTransition(hotel.getReservationStatus(), next);
        hotel.setReservationStatus(next);
        return hotel;
    }

    @Override
    @Transactional(readOnly = true)
    public CoverageResult checkAccommodationCoverage(Long tripId) {
        TripDates dates = tripQuery.getTripDates(tripId);
        if (dates.endDate().isBefore(dates.startDate())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Trip dates are out of order.");
        }

        List<Hotel> stays = hotelRepository.findStaysOverlappingTrip(
            tripId, ReservationStatus.CONFIRMED, dates.startDate(), dates.endDate());
        List<LocalDate> missingNights = dates.startDate().datesUntil(dates.endDate())
            .filter(night -> stays.stream().noneMatch(stay ->
                !night.isBefore(stay.getCheckInDate()) && night.isBefore(stay.getCheckOutDate())))
            .toList();
        return new CoverageResult(missingNights);
    }

    private void checkTransition(ReservationStatus current, ReservationStatus next) {
        if (!current.canChangeTo(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot change reservation status from " + current + " to " + next + ".");
        }
    }
}
