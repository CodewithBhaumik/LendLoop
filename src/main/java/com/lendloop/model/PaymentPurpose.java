package com.lendloop.model;

/** What a payment is for. */
public enum PaymentPurpose {
    SALE_PRICE("Purchase"),
    RENTAL_FEE("Rental fee"),
    SECURITY_DEPOSIT("Security deposit"),
    LATE_FEE("Late fee"),
    DAMAGE_CHARGE("Damage charge"),
    DEPOSIT_REFUND("Deposit refund");

    private final String label;

    PaymentPurpose(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
