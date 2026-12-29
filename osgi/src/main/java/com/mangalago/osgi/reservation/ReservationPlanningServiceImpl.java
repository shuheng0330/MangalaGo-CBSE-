package com.mangalago.osgi.reservation;

import com.mangalago.osgi.demo.PenangTripStore;
import com.mangalago.osgi.persistence.DemoDatabase;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Component(service = IReservationPlanning.class)
public final class ReservationPlanningServiceImpl implements IReservationPlanning {
    private final PenangTripStore trips;
    private final ReservationJdbcStore store;

    @Activate
    public ReservationPlanningServiceImpl(@Reference PenangTripStore trips, @Reference DemoDatabase database) {
        this.trips = trips;
        this.store = new ReservationJdbcStore(database);
    }

    @Override
    public List<Flight> flights(long tripId) throws SQLException {
        requireTrip(tripId);
        return store.flights(tripId);
    }

    @Override
    public List<Hotel> hotels(long tripId) throws SQLException {
        requireTrip(tripId);
        return store.hotels(tripId);
    }

    @Override
    public Optional<Flight> flight(long id) throws SQLException {
        return store.flight(id);
    }

    @Override
    public Optional<Hotel> hotel(long id) throws SQLException {
        return store.hotel(id);
    }

    @Override
    public Flight createFlight(long tripId, FlightDetails details) throws SQLException {
        requireTrip(tripId);
        validate(details);
        return store.insertFlight(tripId, details);
    }

    @Override
    public Hotel createHotel(long tripId, HotelDetails details) throws SQLException {
        requireTrip(tripId);
        validate(details);
        return store.insertHotel(tripId, details);
    }

    @Override
    public Flight updateFlight(long id, FlightDetails details, boolean allowanceProvided) throws SQLException {
        validate(details);
        return store.updateFlight(id, details, allowanceProvided)
            .orElseThrow(() -> new NoSuchElementException("Flight not found."));
    }

    @Override
    public Hotel updateHotel(long id, HotelDetails details) throws SQLException {
        validate(details);
        return store.updateHotel(id, details)
            .orElseThrow(() -> new NoSuchElementException("Hotel not found."));
    }

    @Override
    public Flight updateFlightStatus(long id, ReservationStatus status) throws SQLException {
        var updated = store.updateFlightStatus(id, status);
        if (updated.isPresent()) {
            return updated.get();
        }
        var current = store.flight(id).orElseThrow(() -> new NoSuchElementException("Flight not found."));
        throw invalidTransition(current.reservationStatus(), status);
    }

    @Override
    public Hotel updateHotelStatus(long id, ReservationStatus status) throws SQLException {
        var updated = store.updateHotelStatus(id, status);
        if (updated.isPresent()) {
            return updated.get();
        }
        var current = store.hotel(id).orElseThrow(() -> new NoSuchElementException("Hotel not found."));
        throw invalidTransition(current.reservationStatus(), status);
    }

    private void requireTrip(long id) throws SQLException {
        if (trips.trip(id).isEmpty()) {
            throw new NoSuchElementException("Trip not found.");
        }
    }

    private static void validate(FlightDetails details) {
        requireText(details.airline(), "Airline");
        requireText(details.flightNumber(), "Flight number");
        requireText(details.departureAirport(), "Departure airport");
        requireText(details.arrivalAirport(), "Arrival airport");
        requireText(details.departureTime(), "Departure date and time");
        requireText(details.arrivalTime(), "Arrival date and time");
        if (!LocalDateTime.parse(details.departureTime()).isBefore(LocalDateTime.parse(details.arrivalTime()))) {
            throw new IllegalArgumentException("Arrival must be after departure.");
        }
        validateAmount(details.price(), 10, "Price");
        validateAmount(details.cabinAllowanceKg(), 6, "Cabin allowance");
    }

    private static void validate(HotelDetails details) {
        requireText(details.name(), "Hotel name");
        requireText(details.address(), "Address");
        requireText(details.checkInDate(), "Check-in date");
        requireText(details.checkOutDate(), "Check-out date");
        if (!LocalDate.parse(details.checkInDate()).isBefore(LocalDate.parse(details.checkOutDate()))) {
            throw new IllegalArgumentException("Check-out must be after check-in.");
        }
        validateAmount(details.pricePerNight(), 10, "Price per night");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required.");
        }
    }

    private static void validateAmount(BigDecimal amount, int integerDigits, String name) {
        if (amount != null && (amount.signum() < 0 || amount.stripTrailingZeros().scale() > 2
                || amount.compareTo(BigDecimal.TEN.pow(integerDigits)) >= 0)) {
            throw new IllegalArgumentException(name + " must be nonnegative with at most two decimal places.");
        }
    }

    private static IllegalStateException invalidTransition(ReservationStatus current, ReservationStatus next) {
        return new IllegalStateException("Cannot change reservation status from " + current + " to " + next + ".");
    }
}
