package com.lendloop.model;

/** What a complaint is about. The default priority helps admins triage. */
public enum ComplaintCategory {
    FAKE_LISTING("Fake listing", Priority.HIGH),
    MISLEADING_DESCRIPTION("Misleading description", Priority.MEDIUM),
    NON_RETURN("Rented item not returned", Priority.HIGH),
    DAMAGED_ITEM("Item returned damaged", Priority.MEDIUM),
    PAYMENT_DISPUTE("Payment or deposit dispute", Priority.HIGH),
    FRAUDULENT_ACCOUNT("Fraudulent account", Priority.HIGH),
    HARASSMENT("Harassment or inappropriate messages", Priority.HIGH),
    OTHER("Something else", Priority.LOW);

    private final String label;
    private final Priority defaultPriority;

    ComplaintCategory(String label, Priority defaultPriority) {
        this.label = label;
        this.defaultPriority = defaultPriority;
    }

    public String getLabel() {
        return label;
    }

    public Priority getDefaultPriority() {
        return defaultPriority;
    }

    /** Categories about money or the physical item of a specific deal. */
    public boolean isTransactionDispute() {
        return this == NON_RETURN || this == DAMAGED_ITEM || this == PAYMENT_DISPUTE;
    }

    @Override
    public String toString() {
        return label;
    }

    /** Case urgency. */
    public enum Priority { LOW, MEDIUM, HIGH }
}
