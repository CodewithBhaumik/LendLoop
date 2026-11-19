package com.lendloop.model;

/** Workflow state of a complaint / dispute case. */
public enum ComplaintStatus {
    OPEN("Open"),
    UNDER_REVIEW("Under review"),
    AWAITING_INFO("Awaiting information"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    private final String label;

    ComplaintStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isOpen() {
        return this == OPEN || this == UNDER_REVIEW || this == AWAITING_INFO;
    }
}
