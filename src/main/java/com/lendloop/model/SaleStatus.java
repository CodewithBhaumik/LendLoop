package com.lendloop.model;

/** State of a sale after the price was agreed. */
public enum SaleStatus {
    AWAITING_HANDOFF("Awaiting handoff"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String label;

    SaleStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
