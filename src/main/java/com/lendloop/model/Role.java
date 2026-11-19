package com.lendloop.model;

/** Access level of an account. */
public enum Role {
    STUDENT("Student"),
    ADMIN("Administrator");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
