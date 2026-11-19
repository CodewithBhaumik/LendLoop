package com.lendloop.model;

/** What the user sees for a rental or loan; OVERDUE is calculated, never stored. */
public enum RentalState {
    AWAITING_PICKUP("Awaiting pickup"),
    ACTIVE("Active"),
    OVERDUE("Overdue"),
    RETURNED("Returned"),
    CANCELLED("Cancelled");

    private final String label;

    RentalState(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
