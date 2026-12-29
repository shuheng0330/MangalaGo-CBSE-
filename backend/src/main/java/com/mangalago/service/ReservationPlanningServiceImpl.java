package com.mangalago.service;

import com.mangalago.model.ComparisonResult;
import com.mangalago.model.CoverageResult;
import com.mangalago.model.Flight;
import com.mangalago.model.Hotel;
import com.mangalago.model.ReservationKey;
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

    @Override
    @Transactional(readOnly = true)
    public ComparisonResult compareReservations(Long tripId, List<ReservationKey> options) {
        if (options.size() != 2 || options.get(0).equals(options.get(1))
                || options.get(0).type() != options.get(1).type()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose two different reservations of the same type.");
        }

        List<Long> ids = options.stream().map(ReservationKey::id).toList();
        List<ComparisonResult.Option> found = switch (options.get(0).type()) {
            case FLIGHT -> flightRepository.findByTripIdAndIdIn(tripId, ids).stream()
                .map(flight -> new ComparisonResult.Option(flight.getId(),
                    flight.getAirline() + " " + flight.getFlightNumber(),
                    flight.getDepartureTime().toString(), flight.getArrivalTime().toString(), flight.getPrice()))
                .toList();
            case HOTEL -> hotelRepository.findByTripIdAndIdIn(tripId, ids).stream()
                .map(hotel -> new ComparisonResult.Option(hotel.getId(), hotel.getName(),
                    hotel.getCheckInDate().toString(), hotel.getCheckOutDate().toString(), hotel.getPricePerNight()))
                .toList();
        };

        if (found.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or both reservations are unavailable for this trip.");
        }

        return new ComparisonResult(found.get(0).id().equals(ids.get(0))
            ? found : List.of(found.get(1), found.get(0)));
    }

    private void checkTransition(ReservationStatus current, ReservationStatus next) {
        if (!current.canChangeTo(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot change reservation status from " + current + " to " + next + ".");
        }
    }
}
