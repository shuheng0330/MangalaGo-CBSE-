package com.mangalago.osgi.persistence;

import org.osgi.service.component.annotations.Component;
import org.postgresql.ds.PGSimpleDataSource;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component(service = DemoDatabase.class)
public final class DemoDatabase {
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

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... parameters) throws SQLException {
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

    public <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... parameters) throws SQLException {
        return query(sql, mapper, parameters).stream().findFirst();
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }
}
