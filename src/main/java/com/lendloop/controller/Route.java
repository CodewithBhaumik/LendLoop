package com.lendloop.controller;

/** Every screen of the application, with its sidebar label and icon. */
public enum Route {
    DASHBOARD("Dashboard", "layout-dashboard"),
    EXPLORE("Explore", "compass"),
    ITEM_DETAILS("Item", "package"),
    BORROWINGS("My Borrowings", "repeat"),
    LISTINGS("My Listings", "package"),
    ADD_ITEM("List an Item", "circle-plus"),
    EDIT_ITEM("Edit Listing", "pencil"),
    QR("QR Handoff", "scan-qr-code"),
    NOTIFICATIONS("Notifications", "bell"),
    PROFILE("Profile", "user-round"),
    ADMIN_OVERVIEW("Overview", "chart-column"),
    ADMIN_USERS("Users", "users"),
    ADMIN_LISTINGS("Listings", "layers"),
    ADMIN_TRANSACTIONS("Transactions", "arrow-left-right"),
    ADMIN_REPORTS("Reports", "flag");

    private final String label;
    private final String icon;

    Route(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String getLabel() {
        return label;
    }

    public String getIcon() {
        return icon;
    }

    /** Sidebar entry that should look selected while this route is shown. */
    public Route navigationParent() {
        switch (this) {
            case ITEM_DETAILS:
                return EXPLORE;
            case EDIT_ITEM:
                return LISTINGS;
            default:
                return this;
        }
    }
}
