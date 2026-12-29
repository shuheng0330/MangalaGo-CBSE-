package com.mangalago.repository;

import com.mangalago.model.Flight;
import com.mangalago.model.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FlightRepository extends JpaRepository<Flight, Long> {
    List<Flight> findByTripId(Long tripId);

    List<Flight> findByTripIdAndIdIn(Long tripId, Collection<Long> ids);

    List<Flight> findByTripIdAndReservationStatusOrderByDepartureTimeAscIdAsc(Long tripId, ReservationStatus status);

    @Query("""
        select flight from Flight flight
        where flight.trip.id = :tripId and flight.reservationStatus = :status
          and flight.departureTime < :to and flight.arrivalTime > :from
          and flight.departureTime < flight.arrivalTime
        order by flight.departureTime, flight.id
        """)
    List<Flight> findFlightsOverlapping(
        @Param("tripId") Long tripId,
        @Param("status") ReservationStatus status,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from Flight reservation where reservation.id = :id")
    Optional<Flight> findForUpdate(@Param("id") Long id);
}
