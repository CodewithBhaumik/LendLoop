package com.lendloop.model;

/** Whether a student's identity (college e-mail + roll number) has been verified. */
public enum VerificationStatus {
    PENDING("Not verified yet"),
    VERIFIED("Verified student"),
    REJECTED("Verification rejected");

    private final String label;

    VerificationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
