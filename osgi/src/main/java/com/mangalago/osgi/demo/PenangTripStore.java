package com.mangalago.osgi.demo;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import com.mangalago.osgi.persistence.DemoDatabase;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Temporary read-only fixture provider until the team's OSGi trip service is wired in. */
@Component(service = PenangTripStore.class)
public final class PenangTripStore {
    private static final String TRIPS =
        "select id, name, destination, description, start_date, end_date, status from trips";
    @Reference
    private DemoDatabase database;

    public List<Trip> trips() throws SQLException {
        return database.query(TRIPS + " order by id", PenangTripStore::trip);
    }

    public List<Trip> trips(String status) throws SQLException {
        return database.query(TRIPS + " where status = ? order by id", PenangTripStore::trip, status);
    }

    public Optional<Trip> trip(long tripId) throws SQLException {
        return database.queryOne(TRIPS + " where id = ?", PenangTripStore::trip, tripId);
    }

    private static Trip trip(ResultSet row) throws SQLException {
        return new Trip(row.getLong("id"), row.getString("name"), row.getString("destination"),
            row.getString("description"), row.getObject("start_date", LocalDate.class).toString(),
            row.getObject("end_date", LocalDate.class).toString(), row.getString("status"));
    }

    public record Trip(long id, String name, String destination, String description, String startDate,
                       String endDate, String status) {
    }
}
