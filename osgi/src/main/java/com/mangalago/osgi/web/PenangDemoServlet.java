package com.mangalago.osgi.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mangalago.osgi.demo.PenangTripStore;
import com.mangalago.osgi.reservation.IReservationPlanning;
import com.mangalago.osgi.reservation.IReservationPlanning.ExpenseDetails;
import com.mangalago.osgi.reservation.IReservationPlanning.FlightDetails;
import com.mangalago.osgi.reservation.IReservationPlanning.HotelDetails;
import com.mangalago.osgi.reservation.IReservationPlanning.ReservationKey;
import com.mangalago.osgi.reservation.ReservationStatus;
import com.mangalago.osgi.reservation.internal.ReservationPlanningServiceImpl.ExpenseServiceUnavailableException;
import com.mangalago.osgi.reservation.internal.ReservationPlanningServiceImpl.InvalidBookingAmountException;
import com.mangalago.osgi.reservation.internal.ReservationPlanningServiceImpl.InvalidTripDatesException;
import jakarta.servlet.Servlet;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component(service = Servlet.class, property = {
    "osgi.http.whiteboard.servlet.pattern=/api/trips/*",
    "osgi.http.whiteboard.servlet.pattern=/api/flights/*",
    "osgi.http.whiteboard.servlet.pattern=/api/hotels/*",
    "osgi.http.whiteboard.servlet.pattern=/api/reservations/*"
})
public final class PenangDemoServlet extends HttpServlet {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final System.Logger LOG = System.getLogger(PenangDemoServlet.class.getName());
    private static final String RESERVATIONS_ROUTE = "/api/reservations";
    private static final String POSITIVE_ID = "([1-9][0-9]{0,18})";
    private static final Pattern ID = Pattern.compile("/" + POSITIVE_ID);
    private static final Pattern TRIP = Pattern.compile("/trip/" + POSITIVE_ID);
    private static final Pattern COVERAGE = Pattern.compile("/trip/" + POSITIVE_ID + "/coverage");
    private static final Pattern COMPARISON = Pattern.compile("/trip/" + POSITIVE_ID + "/compare");
    private static final Pattern BOOKED_PERIODS = Pattern.compile("/trip/" + POSITIVE_ID + "/booked-periods");
    private static final Pattern FLIGHT_PACKING_CONTEXT = Pattern.compile("/trip/" + POSITIVE_ID + "/flight-packing-context");
    private static final Pattern EXPENSE = Pattern.compile("/([^/]+)/" + POSITIVE_ID + "/expense");
    private static final Pattern REFUND_ESTIMATE = Pattern.compile("/([^/]+)/" + POSITIVE_ID + "/refund-estimate");
    private static final Pattern STATUS = Pattern.compile("/status/(PLANNING|CONFIRMED|COMPLETED|CANCELLED)");
    private static final Pattern RESERVATION_STATUS = Pattern.compile("/" + POSITIVE_ID + "/status");

    @Reference
    private PenangTripStore trips;

    @Reference
    private IReservationPlanning reservations;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handle(response, HttpServletResponse.SC_OK, () -> {
            String path = path(request);
            String route = request.getServletPath();
            if ("/api/trips".equals(route)) {
                return getTrip(path);
            }
            if (RESERVATIONS_ROUTE.equals(route)) {
                var expense = EXPENSE.matcher(path);
                if (expense.matches()) {
                    return reservations.findReservationExpense(reservationKey(expense)).orElse(null);
                }
                var refund = REFUND_ESTIMATE.matcher(path);
                if (refund.matches()) {
                    return reservations.estimateCancellationRefund(reservationKey(refund), cancellationFee(request));
                }
                if (BOOKED_PERIODS.matcher(path).matches()) {
                    return bookedPeriods(request, id(BOOKED_PERIODS.matcher(path)));
                }
                if (FLIGHT_PACKING_CONTEXT.matcher(path).matches()) {
                    return flightPackingContext(id(FLIGHT_PACKING_CONTEXT.matcher(path)));
                }
                return compare(request, id(COMPARISON.matcher(path)));
            }
            var coverage = COVERAGE.matcher(path);
            if ("/api/hotels".equals(route) && coverage.matches()) {
                return reservations.checkAccommodationCoverage(id(coverage));
            }
            boolean flight = isFlight(request);
            var trip = TRIP.matcher(path);
            if (trip.matches()) {
                long tripId = id(trip);
                return flight ? reservations.flights(tripId) : reservations.hotels(tripId);
            }
            long reservationId = id(ID.matcher(path));
            return flight
                ? reservations.flight(reservationId).orElseThrow(() -> new NoSuchElementException("Flight not found."))
                : reservations.hotel(reservationId).orElseThrow(() -> new NoSuchElementException("Hotel not found."));
        });
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        var expense = EXPENSE.matcher(path(request));
        if (RESERVATIONS_ROUTE.equals(request.getServletPath()) && expense.matches()) {
            handle(response, HttpServletResponse.SC_OK, () -> reservations.recordReservationExpense(reservationKey(expense),
                JSON.readerFor(ExpenseDetails.class).without(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                    .readValue(objectBody(request))));
            return;
        }
        if (!isBookingRoute(request)) {
            super.doPost(request, response);
            return;
        }
        handle(response, HttpServletResponse.SC_CREATED, () -> {
            long tripId = id(TRIP.matcher(path(request)));
            ObjectNode body = objectBody(request);
            return isFlight(request)
                ? reservations.createFlight(tripId, fields(body, FlightDetails.class))
                : reservations.createHotel(tripId, fields(body, HotelDetails.class));
        });
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        if (!isBookingRoute(request)) {
            super.doPut(request, response);
            return;
        }
        handle(response, HttpServletResponse.SC_OK, () -> {
            String path = path(request);
            boolean flight = isFlight(request);
            var transition = RESERVATION_STATUS.matcher(path);
            if (transition.matches()) {
                long reservationId = id(transition);
                JsonNode value = objectBody(request).path("status");
                if (!value.isTextual()) {
                    throw new IllegalArgumentException("Reservation status is required.");
                }
                var next = ReservationStatus.valueOf(value.textValue());
                return flight ? reservations.updateFlightStatus(reservationId, next)
                    : reservations.updateHotelStatus(reservationId, next);
            }

            long reservationId = id(ID.matcher(path));
            var body = objectBody(request);
            return flight
                ? reservations.updateFlight(reservationId, fields(body, FlightDetails.class), body.has("cabinAllowanceKg"))
                : reservations.updateHotel(reservationId, fields(body, HotelDetails.class));
        });
    }

    private IReservationPlanning.ComparisonResult compare(HttpServletRequest request, long tripId) throws SQLException {
        String type = request.getParameter("type");
        String ids = request.getParameter("ids");
        if (type == null || ids == null) {
            throw new IllegalArgumentException("Choose two to four reservations to compare.");
        }
        ReservationKey.Type kind = ReservationKey.Type.valueOf(type);
        var options = Arrays.stream(ids.split(",", -1))
            .map(value -> new ReservationKey(kind, Long.parseLong(value.trim())))
            .toList();
        return reservations.compareReservations(tripId, options);
    }

    private List<BookedPeriodResponse> bookedPeriods(HttpServletRequest request, long tripId) throws SQLException {
        String from = request.getParameter("from");
        String to = request.getParameter("to");
        if (from == null || to == null) {
            throw new IllegalArgumentException("Enter the start and end of the booking window.");
        }
        LocalDateTime start;
        LocalDateTime end;
        try {
            start = LocalDateTime.parse(from);
            end = LocalDateTime.parse(to);
        } catch (DateTimeParseException invalid) {
            throw new IllegalArgumentException("Enter the booking window as local dates and times.");
        }
        return reservations.getBookedPeriods(tripId, start, end).stream()
            .map(period -> new BookedPeriodResponse(period.flightId(),
                period.start().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                period.end().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)))
            .toList();
    }

    private List<FlightPackingResponse> flightPackingContext(long tripId) throws SQLException {
        return reservations.getFlightPackingContext(tripId).stream()
            .map(flight -> new FlightPackingResponse(flight.flightId(), flight.flightNumber(),
                flight.departureTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), flight.cabinAllowanceKg()))
            .toList();
    }

    private record BookedPeriodResponse(long flightId, String start, String end) {
    }

    private record FlightPackingResponse(long flightId, String flightNumber, String departureTime,
                                         BigDecimal cabinAllowanceKg) {
    }

    private static BigDecimal cancellationFee(HttpServletRequest request) {
        String fee = request.getParameter("feePercent");
        try {
            return fee == null ? null : new BigDecimal(fee.trim());
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Enter a valid cancellation fee percentage.");
        }
    }

    private Object getTrip(String path) throws SQLException {
        if (path.isEmpty() || "/".equals(path)) {
            return trips.trips();
        }
        var status = STATUS.matcher(path);
        if (status.matches()) {
            return trips.trips(status.group(1));
        }
        return trips.trip(id(ID.matcher(path))).orElseThrow(() -> new NoSuchElementException("Trip not found."));
    }

    private static boolean isBookingRoute(HttpServletRequest request) {
        return isFlight(request) || "/api/hotels".equals(request.getServletPath());
    }

    private static boolean isFlight(HttpServletRequest request) {
        return "/api/flights".equals(request.getServletPath());
    }

    private static String path(HttpServletRequest request) {
        return request.getPathInfo() == null ? "" : request.getPathInfo();
    }

    private static ReservationKey reservationKey(Matcher matcher) {
        return new ReservationKey(ReservationKey.Type.valueOf(matcher.group(1)), Long.parseLong(matcher.group(2)));
    }

    private static long id(Matcher matcher) {
        if (!matcher.matches()) {
            throw new NoSuchElementException("Route not found.");
        }
        return Long.parseLong(matcher.group(1));
    }

    private static ObjectNode objectBody(HttpServletRequest request) throws IOException {
        if (JSON.readTree(request.getInputStream()) instanceof ObjectNode object) {
            return object;
        }
        throw new IllegalArgumentException("An object body is required.");
    }

    private static <T> T fields(ObjectNode body, Class<T> type) throws IOException {
        return JSON.readerFor(type).without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .readValue(body);
    }

    private void handle(HttpServletResponse response, int success, Query query) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        try {
            Object result = query.run();
            if (result == null) {
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            } else {
                writeJson(response, success, result);
            }
        } catch (NoSuchElementException missing) {
            writeJson(response, HttpServletResponse.SC_NOT_FOUND, Map.of("message", missing.getMessage()));
        } catch (InvalidTripDatesException | InvalidBookingAmountException invalid) {
            writeJson(response, 422, Map.of("message", invalid.getMessage()));
        } catch (IllegalStateException conflict) {
            writeJson(response, HttpServletResponse.SC_CONFLICT, Map.of("message", conflict.getMessage()));
        } catch (JsonProcessingException | DateTimeParseException invalid) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("message", "Check the reservation fields and dates."));
        } catch (IllegalArgumentException invalid) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("message", invalid.getMessage()));
        } catch (ExpenseServiceUnavailableException unavailable) {
            writeJson(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, Map.of("message", unavailable.getMessage()));
        } catch (SQLException unavailable) {
            LOG.log(System.Logger.Level.ERROR, "Could not access the OSGi reservations.", unavailable);
            writeJson(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                Map.of("message", "The OSGi demo database is unavailable."));
        }
    }

    private static void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        JSON.writeValue(response.getWriter(), body);
    }

    @FunctionalInterface
    private interface Query {
        Object run() throws SQLException, IOException;
    }
}
