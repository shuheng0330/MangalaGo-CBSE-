package com.mangalago.service;

import com.mangalago.model.TripDates;

public interface ITripQuery {
    TripDates getTripDates(Long tripId);
}
