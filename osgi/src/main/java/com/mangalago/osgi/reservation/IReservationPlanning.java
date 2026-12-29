package com.mangalago.osgi.reservation;

import com.mangalago.osgi.expense.IReservationExpense.ExpenseSyncResult;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IReservationPlanning {
    List<Flight> flights(long tripId) throws SQLException;
    List<Hotel> hotels(long tripId) throws SQLException;
    Optional<Flight> flight(long id) throws SQLException;
    Optional<Hotel> hotel(long id) throws SQLException;
    Flight createFlight(long tripId, FlightDetails details) throws SQLException;
    Hotel createHotel(long tripId, HotelDetails details) throws SQLException;
    Flight updateFlight(long id, FlightDetails details, boolean allowanceProvided) throws SQLException;
    Hotel updateHotel(long id, HotelDetails details) throws SQLException;
    Flight updateFlightStatus(long id, ReservationStatus status) throws SQLException;
    Hotel updateHotelStatus(long id, ReservationStatus status) throws SQLException;
    CoverageResult checkAccommodationCoverage(long tripId) throws SQLException;
    ComparisonResult compareReservations(long tripId, List<ReservationKey> options) throws SQLException;
    RefundEstimate estimateCancellationRefund(ReservationKey key, BigDecimal feePercent) throws SQLException;
    List<BookedPeriod> getBookedPeriods(long tripId, LocalDateTime from, LocalDateTime to) throws SQLException;
    List<FlightPackingContext> getFlightPackingContext(long tripId) throws SQLException;
    ExpenseSyncResult recordReservationExpense(ReservationKey key, ExpenseDetails details) throws SQLException;
    Optional<ExpenseSyncResult> findReservationExpense(ReservationKey key) throws SQLException;

    record ExpenseDetails(Long payerMemberId, List<Long> splitMemberIds) {
    }

    record BookedPeriod(long flightId, LocalDateTime start, LocalDateTime end) {
    }

    record FlightPackingContext(long flightId, String flightNumber, LocalDateTime departureTime,
                                BigDecimal cabinAllowanceKg) {
    }

    record RefundEstimate(BigDecimal bookingAmount, BigDecimal feeAmount, BigDecimal refundAmount) {
    }

    record CoverageResult(List<String> missingNights) {
    }

    record ReservationKey(Type type, long id) {
        public enum Type {
            FLIGHT, HOTEL
        }
    }

    record ComparisonResult(List<Option> options) {
        public record Option(long id, String name, String startsAt, String endsAt, BigDecimal price) {
        }
    }

    record FlightDetails(String airline, String flightNumber, String departureAirport, String arrivalAirport,
                         String departureTime, String arrivalTime, BigDecimal price, BigDecimal cabinAllowanceKg) {
    }

    record HotelDetails(String name, String address, String city, String checkInDate, String checkOutDate,
                        BigDecimal pricePerNight) {
    }

    record Flight(long id, String airline, String flightNumber, String departureAirport, String arrivalAirport,
                  String departureTime, String arrivalTime, BigDecimal price, BigDecimal cabinAllowanceKg,
                  ReservationStatus reservationStatus) {
    }

    record Hotel(long id, String name, String address, String city, String checkInDate, String checkOutDate,
                 BigDecimal pricePerNight, ReservationStatus reservationStatus) {
    }
}
