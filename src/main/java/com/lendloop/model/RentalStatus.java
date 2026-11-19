package com.lendloop.model;

/** Stored state of a free loan or paid rental. */
public enum RentalStatus {
    AWAITING_PICKUP,
    ACTIVE,
    RETURNED,
    CANCELLED
}
