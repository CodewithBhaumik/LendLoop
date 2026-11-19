package com.lendloop.model;

/**
 * Trust & Safety category of an account. Only administrators change it: risk scores
 * help them decide whom to review, but never label anyone automatically.
 */
public enum TrustCategory {
    TRUSTED("Verified / Trusted"),
    NORMAL("Normal"),
    FLAGGED("Flagged"),
    UNDER_INVESTIGATION("Under investigation"),
    CONFIRMED_VIOLATION("Confirmed violation");

    private final String label;

    TrustCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
