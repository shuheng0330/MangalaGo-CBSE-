package com.mangalago.osgi.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mangalago.osgi.demo.PenangTripStore;
import jakarta.servlet.Servlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import java.util.regex.Pattern;

@Component(service = Servlet.class, property = {
    "osgi.http.whiteboard.servlet.pattern=/api/trips/*",
    "osgi.http.whiteboard.servlet.pattern=/api/flights/trip/*",
    "osgi.http.whiteboard.servlet.pattern=/api/hotels/trip/*"
})
public final class PenangDemoServlet extends HttpServlet {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final System.Logger LOG = System.getLogger(PenangDemoServlet.class.getName());
    private static final Pattern TRIP_ID = Pattern.compile("/([1-9][0-9]{0,18})");
    private static final Pattern STATUS = Pattern.compile("/status/(PLANNING|CONFIRMED|COMPLETED|CANCELLED)");

    @Reference
    private PenangTripStore store;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        String route = request.getServletPath();
        String path = request.getPathInfo();
        try {
            if ("/api/trips".equals(route)) {
                if (path == null || "/".equals(path)) {
                    writeJson(response, HttpServletResponse.SC_OK, store.trips());
                    return;
                }
                var status = STATUS.matcher(path);
                if (status.matches()) {
                    writeJson(response, HttpServletResponse.SC_OK, store.trips(status.group(1)));
                    return;
                }
            }

            var id = TRIP_ID.matcher(path == null ? "" : path);
            if (!id.matches()) {
                writeJson(response, HttpServletResponse.SC_NOT_FOUND, Map.of("message", "Route not found."));
                return;
            }
            long tripId = Long.parseLong(id.group(1));
            var trip = store.trip(tripId);
            if (trip.isEmpty()) {
                writeJson(response, HttpServletResponse.SC_NOT_FOUND, Map.of("message", "Trip not found."));
                return;
            }
            Object result = switch (route) {
                case "/api/flights/trip" -> store.flights(tripId);
                case "/api/hotels/trip" -> store.hotels(tripId);
                default -> trip.get();
            };
            writeJson(response, HttpServletResponse.SC_OK, result);
        } catch (NumberFormatException invalidId) {
            writeJson(response, HttpServletResponse.SC_BAD_REQUEST, Map.of("message", "Invalid trip ID."));
        } catch (SQLException unavailable) {
            LOG.log(System.Logger.Level.ERROR, "Could not read the Penang demo data.", unavailable);
            writeJson(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                Map.of("message", "The OSGi demo database is unavailable."));
        }
    }

    private void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        JSON.writeValue(response.getWriter(), body);
    }
}
