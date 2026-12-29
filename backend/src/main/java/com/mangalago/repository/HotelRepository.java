package com.mangalago.repository;

import com.mangalago.model.Hotel;
import com.mangalago.model.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface HotelRepository extends JpaRepository<Hotel, Long> {
    List<Hotel> findByTripId(Long tripId);

    List<Hotel> findByTripIdAndIdIn(Long tripId, Collection<Long> ids);

    @Query("""
        select hotel from Hotel hotel
        where hotel.trip.id = :tripId and hotel.reservationStatus = :status
          and hotel.checkInDate < :endDate and hotel.checkOutDate > :startDate
        """)
    List<Hotel> findStaysOverlappingTrip(
        @Param("tripId") Long tripId,
        @Param("status") ReservationStatus status,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from Hotel reservation where reservation.id = :id")
    Optional<Hotel> findForUpdate(@Param("id") Long id);
}
