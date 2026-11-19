package com.lendloop.model;

/** What a QR handoff code confirms. */
public enum QrPurpose {
    PICKUP("Pickup"),
    RETURN("Return"),
    HANDOFF("Sale handoff");

    private final String label;

    QrPurpose(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
