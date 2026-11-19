package com.lendloop.model;

/** Explainable signals that an account may need human review. */
public enum RiskIndicator {
    MULTIPLE_COMPLAINTS("Multiple complaints"),
    FAILED_TRANSACTIONS("Failed or disputed deals"),
    EXCESSIVE_CANCELLATIONS("Excessive cancellations"),
    DUPLICATE_LISTINGS("Suspicious duplicate listings"),
    NON_RETURNS("Repeated late or missing returns"),
    RATING_MANIPULATION("Possible rating manipulation"),
    SHARED_REGISTRATION_DETAILS("Details shared with other accounts"),
    MISLEADING_LISTINGS("Reports of fake or misleading listings");

    private final String label;

    RiskIndicator(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Severity of a signal. */
    public enum Severity { LOW, MEDIUM, HIGH }

    /** Review state of a raised flag. */
    public enum FlagStatus { OPEN, REVIEWED, DISMISSED, CLEARED }
}
