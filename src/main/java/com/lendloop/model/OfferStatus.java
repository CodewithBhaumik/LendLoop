package com.lendloop.model;

/** State of one offer inside a negotiation. */
public enum OfferStatus {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected"),
    COUNTERED("Countered"),
    WITHDRAWN("Withdrawn"),
    EXPIRED("Expired"),
    CANCELLED("Cancelled");

    private final String label;

    OfferStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
