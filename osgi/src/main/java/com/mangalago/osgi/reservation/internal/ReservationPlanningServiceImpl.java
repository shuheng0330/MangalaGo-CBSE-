package com.mangalago.osgi.reservation.internal;

import com.mangalago.osgi.demo.PenangTripStore;
import com.mangalago.osgi.expense.IReservationExpense;
import com.mangalago.osgi.expense.IReservationExpense.ExpenseSyncResult;
import com.mangalago.osgi.expense.IReservationExpense.ReservationExpense;
import com.mangalago.osgi.persistence.DemoDatabase;
import com.mangalago.osgi.reservation.IReservationPlanning;
import com.mangalago.osgi.reservation.ReservationStatus;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.component.annotations.ReferenceCardinality;
import org.osgi.service.component.annotations.ReferencePolicy;
import org.osgi.service.component.annotations.ReferencePolicyOption;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.stream.Collectors;

@Component(service = IReservationPlanning.class)
public final class ReservationPlanningServiceImpl implements IReservationPlanning {
    private final PenangTripStore trips;
    private final ReservationJdbcStore store;

    @Reference(cardinality = ReferenceCardinality.OPTIONAL, policy = ReferencePolicy.DYNAMIC,
        policyOption = ReferencePolicyOption.GREEDY)
    private volatile IReservationExpense reservationExpenses;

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

    @Override
    public CoverageResult checkAccommodationCoverage(long tripId) throws SQLException {
        var trip = requireTrip(tripId);
        LocalDate start = LocalDate.parse(trip.startDate());
        LocalDate end = LocalDate.parse(trip.endDate());
        if (end.isBefore(start)) {
            throw new InvalidTripDatesException();
        }

        var stays = store.hotels(tripId).stream()
            .filter(hotel -> hotel.reservationStatus() == ReservationStatus.CONFIRMED)
            .map(hotel -> new Stay(LocalDate.parse(hotel.checkInDate()), LocalDate.parse(hotel.checkOutDate())))
            .toList();
        return new CoverageResult(start.datesUntil(end)
            .filter(night -> stays.stream().noneMatch(stay -> stay.covers(night)))
            .map(LocalDate::toString)
            .toList());
    }

    @Override
    public ComparisonResult compareReservations(long tripId, List<ReservationKey> options) throws SQLException {
        if (options.size() < 2 || options.size() > 4
                || options.stream().distinct().count() != options.size()
                || options.stream().anyMatch(option -> option.type() != options.get(0).type())) {
            throw new IllegalArgumentException("Choose two to four different reservations of the same type.");
        }

        var ids = options.stream().map(ReservationKey::id).toList();
        var found = switch (options.get(0).type()) {
            case FLIGHT -> store.flights(tripId, ids).stream()
                .map(flight -> new ComparisonResult.Option(flight.id(), flight.airline() + " " + flight.flightNumber(),
                    flight.departureTime(), flight.arrivalTime(), flight.price()))
                .toList();
            case HOTEL -> store.hotels(tripId, ids).stream()
                .map(hotel -> new ComparisonResult.Option(hotel.id(), hotel.name(),
                    hotel.checkInDate(), hotel.checkOutDate(), hotel.pricePerNight()))
                .toList();
        };
        if (found.size() != ids.size()) {
            throw new NoSuchElementException("One or more reservations are unavailable for this trip.");
        }
        var optionsById = found.stream().collect(Collectors.toMap(ComparisonResult.Option::id, option -> option));
        return new ComparisonResult(ids.stream().map(optionsById::get).toList());
    }

    @Override
    public RefundEstimate estimateCancellationRefund(ReservationKey key, BigDecimal feePercent) throws SQLException {
        if (feePercent == null || feePercent.signum() < 0 || feePercent.compareTo(BigDecimal.valueOf(100)) > 0
                || feePercent.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Enter a cancellation fee from 0 to 100% with up to two decimal places.");
        }

        BigDecimal bookingAmount = switch (key.type()) {
            case FLIGHT -> bookingPrice(store.flight(key.id())
                .orElseThrow(() -> new NoSuchElementException("Flight not found.")).price());
            case HOTEL -> store.hotel(key.id()).map(this::hotelBookingAmount)
                .orElseThrow(() -> new NoSuchElementException("Hotel not found."));
        };
        BigDecimal total = bookingAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = total.multiply(feePercent.movePointLeft(2)).setScale(2, RoundingMode.HALF_UP);
        return new RefundEstimate(total, fee, total.subtract(fee));
    }

    @Override
    public List<BookedPeriod> getBookedPeriods(long tripId, LocalDateTime from, LocalDateTime to) throws SQLException {
        if (from == null || to == null || !from.isBefore(to)) {
            throw new IllegalArgumentException("The end of the window must be after its start.");
        }
        return store.bookedPeriods(tripId, from, to);
    }

    @Override
    public List<FlightPackingContext> getFlightPackingContext(long tripId) throws SQLException {
        return store.flightPackingContext(tripId);
    }

    @Override
    public ExpenseSyncResult recordReservationExpense(ReservationKey key, ExpenseDetails details) throws SQLException {
        var members = details.splitMemberIds();
        if (details.payerMemberId() == null || details.payerMemberId() <= 0 || members == null || members.isEmpty()
                || members.size() > 100 || members.stream().anyMatch(member -> member == null || member <= 0)) {
            throw new IllegalArgumentException("Enter a payer ID and up to 100 split member IDs as positive whole numbers.");
        }
        if (new HashSet<>(members).size() != members.size()) {
            throw new IllegalArgumentException("Enter each split member once.");
        }

        return store.withLockedExpenseBooking(key, booking -> {
            if (booking.status() != ReservationStatus.CONFIRMED) {
                throw new IllegalStateException("Confirm the booking before recording its cost.");
            }
            BigDecimal amount = switch (key.type()) {
                case FLIGHT -> bookingPrice(booking.price());
                case HOTEL -> hotelBookingAmount(booking.price(), booking.checkIn(), booking.checkOut());
            };
            return expenseProvider().upsertReservationExpense(new ReservationExpense(booking.tripId(), key,
                amount.setScale(2, RoundingMode.HALF_UP), details.payerMemberId(), List.copyOf(members)));
        });
    }

    @Override
    public Optional<ExpenseSyncResult> findReservationExpense(ReservationKey key) throws SQLException {
        long tripId = store.expenseTripId(key);
        return expenseProvider().findReservationExpense(tripId, key);
    }

    private IReservationExpense expenseProvider() {
        IReservationExpense provider = reservationExpenses;
        if (provider == null) {
            throw new ExpenseServiceUnavailableException();
        }
        return provider;
    }

    public static final class ExpenseServiceUnavailableException extends RuntimeException {
        private ExpenseServiceUnavailableException() {
            super("Shared Expenses is not connected.");
        }
    }

    private BigDecimal hotelBookingAmount(Hotel hotel) {
        return hotelBookingAmount(hotel.pricePerNight(), LocalDate.parse(hotel.checkInDate()),
            LocalDate.parse(hotel.checkOutDate()));
    }

    private static BigDecimal hotelBookingAmount(BigDecimal price, LocalDate checkIn, LocalDate checkOut) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights <= 0) {
            throw new InvalidBookingAmountException("Set checkout after check-in to calculate the booking amount.");
        }
        return bookingPrice(price).multiply(BigDecimal.valueOf(nights));
    }

    private static BigDecimal bookingPrice(BigDecimal price) {
        if (price == null || price.signum() < 0) {
            throw new InvalidBookingAmountException("Save a valid booking price first.");
        }
        return price;
    }

    public static final class InvalidBookingAmountException extends RuntimeException {
        private InvalidBookingAmountException(String message) {
            super(message);
        }
    }

    public static final class InvalidTripDatesException extends RuntimeException {
        public InvalidTripDatesException() {
            super("Trip dates are out of order.");
        }
    }

    private record Stay(LocalDate checkIn, LocalDate checkOut) {
        boolean covers(LocalDate night) {
            return !night.isBefore(checkIn) && night.isBefore(checkOut);
        }
    }

    private PenangTripStore.Trip requireTrip(long id) throws SQLException {
        return trips.trip(id).orElseThrow(() -> new NoSuchElementException("Trip not found."));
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
