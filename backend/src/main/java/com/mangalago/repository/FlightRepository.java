package com.mangalago.repository;

import com.mangalago.model.Flight;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FlightRepository extends JpaRepository<Flight, Long> {
    List<Flight> findByTripId(Long tripId);

    List<Flight> findByTripIdAndIdIn(Long tripId, Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from Flight reservation where reservation.id = :id")
    Optional<Flight> findForUpdate(@Param("id") Long id);
}
