package com.mangalago.osgi.reservation.internal;

import com.mangalago.osgi.persistence.DemoDatabase;
import com.mangalago.osgi.reservation.IReservationPlanning.BookedPeriod;
import com.mangalago.osgi.reservation.IReservationPlanning.Flight;
import com.mangalago.osgi.reservation.IReservationPlanning.FlightDetails;
import com.mangalago.osgi.reservation.IReservationPlanning.FlightPackingContext;
import com.mangalago.osgi.reservation.IReservationPlanning.Hotel;
import com.mangalago.osgi.reservation.IReservationPlanning.HotelDetails;
import com.mangalago.osgi.reservation.IReservationPlanning.ReservationKey;
import com.mangalago.osgi.reservation.ReservationStatus;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

final class ReservationJdbcStore {
    private static final String FLIGHT_COLUMNS = """
        id, airline, flight_number, departure_airport, arrival_airport, departure_time, arrival_time,
        price, cabin_allowance_kg, reservation_status
        """;
    private static final String HOTEL_COLUMNS = """
        id, name, address, city, check_in_date, check_out_date, price_per_night, reservation_status
        """;
    private final DemoDatabase database;

    ReservationJdbcStore(DemoDatabase database) {
        this.database = database;
    }

    List<Flight> flights(long tripId) throws SQLException {
        return database.query("select " + FLIGHT_COLUMNS + " from flights where trip_id = ? order by departure_time, id",
            ReservationJdbcStore::flight, tripId);
    }

    List<BookedPeriod> bookedPeriods(long tripId, LocalDateTime from, LocalDateTime to) throws SQLException {
        return database.query("""
            select id, departure_time, arrival_time
            from flights
            where trip_id = ? and reservation_status = 'CONFIRMED'
                and departure_time < ? and arrival_time > ? and departure_time < arrival_time
            order by departure_time, id
            """, row -> new BookedPeriod(row.getLong("id"),
                row.getObject("departure_time", LocalDateTime.class), row.getObject("arrival_time", LocalDateTime.class)),
            tripId, to, from);
    }

    List<FlightPackingContext> flightPackingContext(long tripId) throws SQLException {
        return database.query("""
            select id, flight_number, departure_time, cabin_allowance_kg
            from flights
            where trip_id = ? and reservation_status = 'CONFIRMED'
            order by departure_time, id
            """, row -> new FlightPackingContext(row.getLong("id"), row.getString("flight_number"),
                row.getObject("departure_time", LocalDateTime.class), row.getBigDecimal("cabin_allowance_kg")),
            tripId);
    }

    List<Hotel> hotels(long tripId) throws SQLException {
        return database.query("select " + HOTEL_COLUMNS + " from hotels where trip_id = ? order by check_in_date, id",
            ReservationJdbcStore::hotel, tripId);
    }

    List<Flight> flights(long tripId, List<Long> ids) throws SQLException {
        return selected(FLIGHT_COLUMNS, "flights", tripId, ids, ReservationJdbcStore::flight);
    }

    List<Hotel> hotels(long tripId, List<Long> ids) throws SQLException {
        return selected(HOTEL_COLUMNS, "hotels", tripId, ids, ReservationJdbcStore::hotel);
    }

    private <T> List<T> selected(String columns, String table, long tripId, List<Long> ids,
                                 DemoDatabase.RowMapper<T> mapper) throws SQLException {
        String placeholders = String.join(", ", Collections.nCopies(ids.size(), "?"));
        List<Long> parameters = new ArrayList<>(ids.size() + 1);
        parameters.add(tripId);
        parameters.addAll(ids);
        return database.query("select " + columns + " from " + table + " where trip_id = ? and id in ("
            + placeholders + ")", mapper, parameters.toArray());
    }

    long expenseTripId(ReservationKey key) throws SQLException {
        return database.queryOne("select trip_id from " + bookingTable(key) + " where id = ?",
            row -> row.getLong("trip_id"), key.id()).orElseThrow(() -> missingBooking(key));
    }

    <T> T withLockedExpenseBooking(ReservationKey key, BookingOperation<T> operation) throws SQLException {
        String priceAndDates = switch (key.type()) {
            case FLIGHT -> "price, null::date as check_in_date, null::date as check_out_date";
            case HOTEL -> "price_per_night as price, check_in_date, check_out_date";
        };
        String sql = "select trip_id, reservation_status, " + priceAndDates + " from " + bookingTable(key)
            + " where id = ? for no key update";
        return database.withLockedRow(sql, row -> {
            if (!row.next()) {
                throw missingBooking(key);
            }
            return operation.run(new ExpenseBooking(row.getLong("trip_id"),
                ReservationStatus.valueOf(row.getString("reservation_status")), row.getBigDecimal("price"),
                row.getObject("check_in_date", LocalDate.class), row.getObject("check_out_date", LocalDate.class)));
        }, key.id());
    }

    private static String bookingTable(ReservationKey key) {
        return switch (key.type()) {
            case FLIGHT -> "flights";
            case HOTEL -> "hotels";
        };
    }

    private static NoSuchElementException missingBooking(ReservationKey key) {
        return new NoSuchElementException(key.type() == ReservationKey.Type.FLIGHT ? "Flight not found." : "Hotel not found.");
    }

    record ExpenseBooking(long tripId, ReservationStatus status, BigDecimal price, LocalDate checkIn, LocalDate checkOut) {
    }

    @FunctionalInterface
    interface BookingOperation<T> {
        T run(ExpenseBooking booking) throws SQLException;
    }

    Optional<Flight> flight(long id) throws SQLException {
        return database.queryOne("select " + FLIGHT_COLUMNS + " from flights where id = ?",
            ReservationJdbcStore::flight, id);
    }

    Optional<Hotel> hotel(long id) throws SQLException {
        return database.queryOne("select " + HOTEL_COLUMNS + " from hotels where id = ?",
            ReservationJdbcStore::hotel, id);
    }

    Flight insertFlight(long tripId, FlightDetails details) throws SQLException {
        return database.queryOne("""
            insert into flights (trip_id, airline, flight_number, departure_airport, arrival_airport,
                departure_time, arrival_time, price, cabin_allowance_kg, reservation_status)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
            returning
            """ + FLIGHT_COLUMNS, ReservationJdbcStore::flight, tripId, details.airline(), details.flightNumber(),
            details.departureAirport(), details.arrivalAirport(), LocalDateTime.parse(details.departureTime()),
            LocalDateTime.parse(details.arrivalTime()), details.price(), details.cabinAllowanceKg()).orElseThrow();
    }

    Hotel insertHotel(long tripId, HotelDetails details) throws SQLException {
        return database.queryOne("""
            insert into hotels (trip_id, name, address, city, check_in_date, check_out_date, price_per_night,
                reservation_status)
            values (?, ?, ?, ?, ?, ?, ?, 'PENDING')
            returning
            """ + HOTEL_COLUMNS, ReservationJdbcStore::hotel, tripId, details.name(), details.address(),
            city(details), LocalDate.parse(details.checkInDate()), LocalDate.parse(details.checkOutDate()),
            details.pricePerNight()).orElseThrow();
    }

    Optional<Flight> updateFlight(long id, FlightDetails details, boolean allowanceProvided) throws SQLException {
        return database.queryOne("""
            update flights set airline = ?, flight_number = ?, departure_airport = ?, arrival_airport = ?,
                departure_time = ?, arrival_time = ?, price = ?,
                cabin_allowance_kg = case when ? then ? else cabin_allowance_kg end
            where id = ? returning
            """ + FLIGHT_COLUMNS, ReservationJdbcStore::flight, details.airline(), details.flightNumber(),
            details.departureAirport(), details.arrivalAirport(), LocalDateTime.parse(details.departureTime()),
            LocalDateTime.parse(details.arrivalTime()), details.price(), allowanceProvided, details.cabinAllowanceKg(), id);
    }

    Optional<Hotel> updateHotel(long id, HotelDetails details) throws SQLException {
        return database.queryOne("""
            update hotels set name = ?, address = ?, city = ?, check_in_date = ?, check_out_date = ?,
                price_per_night = ?
            where id = ? returning
            """ + HOTEL_COLUMNS, ReservationJdbcStore::hotel, details.name(), details.address(), city(details),
            LocalDate.parse(details.checkInDate()), LocalDate.parse(details.checkOutDate()), details.pricePerNight(), id);
    }

    Optional<Flight> updateFlightStatus(long id, ReservationStatus status) throws SQLException {
        return changeStatus("flights", FLIGHT_COLUMNS, ReservationJdbcStore::flight, id, status);
    }

    Optional<Hotel> updateHotelStatus(long id, ReservationStatus status) throws SQLException {
        return changeStatus("hotels", HOTEL_COLUMNS, ReservationJdbcStore::hotel, id, status);
    }

    private <T> Optional<T> changeStatus(String table, String columns, DemoDatabase.RowMapper<T> mapper,
                                         long id, ReservationStatus status) throws SQLException {
        String sql = "update " + table + """
             set reservation_status = ?
            where id = ? and (reservation_status = ?
                or (reservation_status = 'PENDING' and ? in ('CONFIRMED', 'CANCELLED'))
                or (reservation_status = 'CONFIRMED' and ? = 'CANCELLED'))
            returning
            """ + columns;
        String next = status.name();
        return database.queryOne(sql, mapper, next, id, next, next, next);
    }

    private static String city(HotelDetails details) {
        return details.city() == null ? "" : details.city();
    }

    private static Flight flight(ResultSet row) throws SQLException {
        return new Flight(row.getLong("id"), row.getString("airline"), row.getString("flight_number"),
            row.getString("departure_airport"), row.getString("arrival_airport"),
            row.getObject("departure_time", LocalDateTime.class).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            row.getObject("arrival_time", LocalDateTime.class).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            row.getBigDecimal("price"), row.getBigDecimal("cabin_allowance_kg"),
            ReservationStatus.valueOf(row.getString("reservation_status")));
    }

    private static Hotel hotel(ResultSet row) throws SQLException {
        return new Hotel(row.getLong("id"), row.getString("name"), row.getString("address"), row.getString("city"),
            row.getObject("check_in_date", LocalDate.class).toString(),
            row.getObject("check_out_date", LocalDate.class).toString(), row.getBigDecimal("price_per_night"),
            ReservationStatus.valueOf(row.getString("reservation_status")));
    }
}
