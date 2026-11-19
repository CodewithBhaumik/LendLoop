package com.lendloop.model;

/** How a (simulated) payment was settled. No real payment gateway is connected. */
public enum PaymentMethod {
    SIMULATED_UPI("UPI (simulated)"),
    CASH("Cash at handoff"),
    DEPOSIT_ADJUSTMENT("Deducted from deposit");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
