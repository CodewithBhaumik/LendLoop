package com.lendloop.model;

import java.time.LocalDateTime;

/**
 * A complaint or dispute case filed by a student. Admins review the evidence and record a
 * resolution; nothing happens to the reported account automatically.
 */
public record Complaint(int id, int complainantId, String complainantName, Integer reportedUserId, String reportedUserName,
                        String reportedRollNumber, Integer itemId, String itemTitle, Integer rentalId, Integer saleId,
                        Integer negotiationId, ComplaintCategory category, String description, ComplaintStatus status,
                        ComplaintCategory.Priority priority, Outcome outcome, String resolutionNotes,
                        Integer assignedAdminId, String assignedAdminName, LocalDateTime createdAt,
                        LocalDateTime updatedAt, LocalDateTime resolvedAt, int evidenceCount) {

    /** Decision recorded when a case is closed. */
    public enum Outcome {
        UPHELD("Complaint upheld"),
        NOT_UPHELD("Not upheld");

        private final String label;

        Outcome(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /** Case number shown to students and admins, e.g. "CASE-0042". */
    public String caseId() {
        return caseId(id);
    }

    public static String caseId(int id) {
        return String.format("CASE-%04d", id);
    }

    /** The deal this case is about, e.g. "Rental #12", or "-" when none. */
    public String transactionReference() {
        if (rentalId != null) {
            return "Rental #" + rentalId;
        }
        if (saleId != null) {
            return "Sale #" + saleId;
        }
        if (negotiationId != null) {
            return "Chat #" + negotiationId;
        }
        return "-";
    }

    public boolean isOpen() {
        return status.isOpen();
    }
}
