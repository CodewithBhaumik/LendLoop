package com.lendloop.model;

/** Whether an account may sign in. */
public enum UserStatus {
    ACTIVE("Active"),
    SUSPENDED("Suspended");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
