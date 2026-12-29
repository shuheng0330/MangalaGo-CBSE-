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
import com.mangalago.model.ReservationExpense;
import com.mangalago.model.ReservationKey;
import com.mangalago.model.ReservationStatus;
import com.mangalago.model.TripDates;
import com.mangalago.repository.FlightRepository;
import com.mangalago.repository.HotelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservationPlanningServiceImpl implements IReservationPlanning {
    private final FlightRepository flightRepository;
    private final HotelRepository hotelRepository;
    private final ITripQuery tripQuery;
    private final ObjectProvider<IReservationExpense> reservationExpenses;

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
        if (options.size() < 2 || options.size() > 4
                || options.stream().distinct().count() != options.size()
                || options.stream().anyMatch(option -> option.type() != options.get(0).type())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose two to four different reservations of the same type.");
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
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more reservations are unavailable for this trip.");
        }

        var optionsById = found.stream().collect(Collectors.toMap(ComparisonResult.Option::id, option -> option));
        return new ComparisonResult(ids.stream().map(optionsById::get).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public RefundEstimate estimateCancellationRefund(ReservationKey key, BigDecimal feePercent) {
        if (feePercent.signum() < 0 || feePercent.compareTo(BigDecimal.valueOf(100)) > 0
                || feePercent.stripTrailingZeros().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Enter a cancellation fee from 0 to 100% with up to two decimal places.");
        }

        BigDecimal bookingAmount = switch (key.type()) {
            case FLIGHT -> flightRepository.findById(key.id())
                .map(flight -> bookingPrice(flight.getPrice()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found."));
            case HOTEL -> hotelRepository.findById(key.id())
                .map(this::hotelBookingAmount)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hotel not found."));
        };

        BigDecimal total = bookingAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = total.multiply(feePercent.movePointLeft(2)).setScale(2, RoundingMode.HALF_UP);
        return new RefundEstimate(total, fee, total.subtract(fee));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookedPeriod> getBookedPeriods(Long tripId, LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null || !from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end of the window must be after its start.");
        }

        return flightRepository.findFlightsOverlapping(tripId, ReservationStatus.CONFIRMED, from, to).stream()
            .map(flight -> new BookedPeriod(flight.getId(), flight.getDepartureTime(), flight.getArrivalTime()))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FlightPackingContext> getFlightPackingContext(Long tripId) {
        return flightRepository.findByTripIdAndReservationStatusOrderByDepartureTimeAscIdAsc(
                tripId, ReservationStatus.CONFIRMED).stream()
            .map(flight -> new FlightPackingContext(
                flight.getId(), flight.getFlightNumber(), flight.getDepartureTime(), flight.getCabinAllowanceKg()))
            .toList();
    }

    @Override
    @Transactional
    public ExpenseSyncResult recordReservationExpense(ReservationKey key, ExpenseDetails details) {
        if (new HashSet<>(details.splitMemberIds()).size() != details.splitMemberIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter each split member once.");
        }

        ReservationExpense expense = switch (key.type()) {
            case FLIGHT -> {
                Flight flight = flightRepository.findForUpdate(key.id())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found."));
                requireConfirmed(flight.getReservationStatus());
                yield bookingExpense(flight.getTrip().getId(), key, bookingPrice(flight.getPrice()), details);
            }
            case HOTEL -> {
                Hotel hotel = hotelRepository.findForUpdate(key.id())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hotel not found."));
                requireConfirmed(hotel.getReservationStatus());
                yield bookingExpense(hotel.getTrip().getId(), key, hotelBookingAmount(hotel), details);
            }
        };

        return expenseProvider().upsertReservationExpense(expense);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExpenseSyncResult> findReservationExpense(ReservationKey key) {
        Long tripId = switch (key.type()) {
            case FLIGHT -> flightRepository.findById(key.id()).map(flight -> flight.getTrip().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found."));
            case HOTEL -> hotelRepository.findById(key.id()).map(hotel -> hotel.getTrip().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hotel not found."));
        };
        return expenseProvider().findReservationExpense(tripId, key);
    }

    private IReservationExpense expenseProvider() {
        IReservationExpense provider = reservationExpenses.getIfAvailable();
        if (provider == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Shared Expenses is not connected.");
        }
        return provider;
    }

    private void requireConfirmed(ReservationStatus status) {
        if (status != ReservationStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Confirm the booking before recording its cost.");
        }
    }

    private ReservationExpense bookingExpense(Long tripId, ReservationKey key, BigDecimal amount, ExpenseDetails details) {
        return new ReservationExpense(tripId, key, amount.setScale(2, RoundingMode.HALF_UP),
            details.payerMemberId(), List.copyOf(details.splitMemberIds()));
    }

    private BigDecimal hotelBookingAmount(Hotel hotel) {
        long nights = ChronoUnit.DAYS.between(hotel.getCheckInDate(), hotel.getCheckOutDate());
        if (nights <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Set checkout after check-in to calculate the booking amount.");
        }
        return bookingPrice(hotel.getPricePerNight()).multiply(BigDecimal.valueOf(nights));
    }

    private BigDecimal bookingPrice(Double price) {
        if (price == null || !Double.isFinite(price) || price < 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Save a valid booking price first.");
        }
        return BigDecimal.valueOf(price);
    }

    private void checkTransition(ReservationStatus current, ReservationStatus next) {
        if (!current.canChangeTo(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot change reservation status from " + current + " to " + next + ".");
        }
    }
}
