package com.mangalago.service;

import com.mangalago.model.TripDates;
import com.mangalago.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequiredArgsConstructor
public class TripDatesAdapter implements ITripQuery {
    private final TripRepository tripRepository;

    @Override
    public TripDates getTripDates(Long tripId) {
        return tripRepository.findById(tripId)
            .map(trip -> new TripDates(trip.getStartDate(), trip.getEndDate()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found."));
    }
}
