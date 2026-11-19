package com.lendloop.model;

/** How an item is offered: lent for free, rented for a fee, or sold. */
public enum ListingType {
    FREE("Free", "FREE"),
    RENT("For rent", "FOR RENT"),
    SALE("For sale", "FOR SALE");

    private final String label;
    private final String badge;

    ListingType(String label, String badge) {
        this.label = label;
        this.badge = badge;
    }

    public String getLabel() {
        return label;
    }

    /** Upper-case tag shown on cards, e.g. "FOR RENT". */
    public String getBadge() {
        return badge;
    }

    /** True for listings that are borrowed for a period and then returned. */
    public boolean isBooking() {
        return this != SALE;
    }

    @Override
    public String toString() {
        return label;
    }
}
