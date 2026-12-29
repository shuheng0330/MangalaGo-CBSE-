package com.mangalago.osgi.demo;

import org.osgi.service.component.annotations.Component;
import org.postgresql.ds.PGSimpleDataSource;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Temporary read-only fixture provider until the team's OSGi trip service is wired in. */
@Component(service = PenangTripStore.class)
public final class PenangTripStore {
    private static final String TRIPS =
        "select id, name, destination, description, start_date, end_date, status from trips";
    private final PGSimpleDataSource dataSource = dataSource();

    private static PGSimpleDataSource dataSource() {
        var source = new PGSimpleDataSource();
        source.setURL(System.getenv().getOrDefault(
            "MANGALAGO_OSGI_JDBC_URL", "jdbc:postgresql://127.0.0.1:5434/mangalago_osgi"));
        source.setUser(System.getenv().getOrDefault("MANGALAGO_OSGI_DB_USER", "mangalago_osgi"));
        source.setPassword(System.getenv().getOrDefault("MANGALAGO_OSGI_DB_PASSWORD", "mangalago_osgi_local"));
        source.setConnectTimeout(3);
        return source;
    }

    public List<Trip> trips() throws SQLException {
        return query(TRIPS + " order by id", PenangTripStore::trip);
    }

    public List<Trip> trips(String status) throws SQLException {
        return query(TRIPS + " where status = ? order by id", PenangTripStore::trip, status);
    }

    public Optional<Trip> trip(long tripId) throws SQLException {
        return query(TRIPS + " where id = ?", PenangTripStore::trip, tripId).stream().findFirst();
    }

    public List<Flight> flights(long tripId) throws SQLException {
        return query("""
            select id, airline, flight_number, departure_airport, arrival_airport,
                   departure_time, arrival_time, price, cabin_allowance_kg, reservation_status
            from flights where trip_id = ? order by departure_time, id
            """, row -> new Flight(row.getLong("id"), row.getString("airline"), row.getString("flight_number"),
            row.getString("departure_airport"), row.getString("arrival_airport"),
            row.getObject("departure_time", LocalDateTime.class).toString(),
            row.getObject("arrival_time", LocalDateTime.class).toString(),
            row.getBigDecimal("price"), row.getBigDecimal("cabin_allowance_kg"),
            row.getString("reservation_status")), tripId);
    }

    public List<Hotel> hotels(long tripId) throws SQLException {
        return query("""
            select id, name, address, city, check_in_date, check_out_date, price_per_night, reservation_status
            from hotels where trip_id = ? order by check_in_date, id
            """, row -> new Hotel(row.getLong("id"), row.getString("name"), row.getString("address"),
            row.getString("city"), row.getObject("check_in_date", LocalDate.class).toString(),
            row.getObject("check_out_date", LocalDate.class).toString(), row.getBigDecimal("price_per_night"),
            row.getString("reservation_status")), tripId);
    }

    private static Trip trip(ResultSet row) throws SQLException {
        return new Trip(row.getLong("id"), row.getString("name"), row.getString("destination"),
            row.getString("description"), row.getObject("start_date", LocalDate.class).toString(),
            row.getObject("end_date", LocalDate.class).toString(), row.getString("status"));
    }

    private <T> List<T> query(String sql, RowMapper<T> mapper, Object... parameters) throws SQLException {
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            try (var rows = statement.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rows.next()) {
                    results.add(mapper.map(rows));
                }
                return results;
            }
        }
    }

    @FunctionalInterface
    private interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    public record Trip(long id, String name, String destination, String description, String startDate,
                       String endDate, String status) {
    }

    public record Flight(long id, String airline, String flightNumber, String departureAirport,
                         String arrivalAirport, String departureTime, String arrivalTime, BigDecimal price,
                         BigDecimal cabinAllowanceKg, String reservationStatus) {
    }

    public record Hotel(long id, String name, String address, String city, String checkInDate, String checkOutDate,
                        BigDecimal pricePerNight, String reservationStatus) {
    }
}
