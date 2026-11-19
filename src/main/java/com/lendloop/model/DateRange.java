package com.lendloop.model;

import java.time.LocalDate;

/** An inclusive range of dates, used to show booked periods on the calendar. */
public record DateRange(LocalDate start, LocalDate end) {

    public boolean contains(LocalDate date) {
        return !date.isBefore(start) && !date.isAfter(end);
    }

    public boolean overlaps(LocalDate otherStart, LocalDate otherEnd) {
        return !otherStart.isAfter(end) && !otherEnd.isBefore(start);
    }
}
