package com.lendloop.model;

/** Where a refundable security deposit stands. */
public enum DepositStatus {
    NONE("No deposit"),
    PENDING("Deposit due"),
    HELD("Deposit held"),
    REFUNDED("Deposit refunded"),
    PARTIALLY_REFUNDED("Partly refunded"),
    FORFEITED("Deposit kept"),
    DISPUTED("Deposit disputed");

    private final String label;

    DepositStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
