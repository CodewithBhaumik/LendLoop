package com.lendloop.model;

import java.time.LocalDate;

/** Dates on which the owner has made a rentable item unavailable. */
public record AvailabilityBlock(int id, int itemId, LocalDate startDate, LocalDate endDate, String reason) {

    public boolean overlaps(LocalDate start, LocalDate end) {
        return !start.isAfter(endDate) && !end.isBefore(startDate);
    }
}
