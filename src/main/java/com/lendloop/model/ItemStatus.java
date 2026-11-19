package com.lendloop.model;

/**
 * Lifecycle of a listing. Listings are never physically deleted so that deal history
 * stays intact: DELETED means removed by the owner, REMOVED means taken down by an admin.
 */
public enum ItemStatus {
    AVAILABLE("Active"),
    PAUSED("Paused"),
    RESERVED("Reserved"),
    SOLD("Sold"),
    EXPIRED("Expired"),
    DELETED("Deleted"),
    REMOVED("Removed by admin");

    private final String label;

    ItemStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Still shown under "My Listings" (not deleted). */
    public boolean isManaged() {
        return this != DELETED;
    }
}
