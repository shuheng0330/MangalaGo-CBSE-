package com.mangalago.service;

import com.mangalago.model.Flight;
import com.mangalago.model.Hotel;
import com.mangalago.model.ReservationStatus;
import com.mangalago.repository.FlightRepository;
import com.mangalago.repository.HotelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ReservationPlanningServiceImpl implements IReservationPlanning {
    private final FlightRepository flightRepository;
    private final HotelRepository hotelRepository;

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

    private void checkTransition(ReservationStatus current, ReservationStatus next) {
        if (!current.canChangeTo(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot change reservation status from " + current + " to " + next + ".");
        }
    }
}
