package com.lendloop.trust;

import com.lendloop.common.Refs;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/** Response and request bodies of the Trust & Safety and audit endpoints. */
public final class TrustDtos {

    private TrustDtos() {
    }

    public record AuditEntry(Long id, String action, String reason, String details, Refs.PersonRef admin, Refs.PersonRef target,
                             Long listingId, String listingTitle, Long complaintId, LocalDateTime createdAt) {
        public static AuditEntry of(AdminAction a) {
            return new AuditEntry(a.getId(), a.getAction().name(), a.getReason(), a.getDetails(), Refs.PersonRef.of(a.getAdmin()),
                    Refs.PersonRef.of(a.getTargetUser()), a.getListing() == null ? null : a.getListing().getId(),
                    a.getListing() == null ? null : a.getListing().getTitle(),
                    a.getComplaint() == null ? null : a.getComplaint().getId(), a.getCreatedAt());
        }
    }

    public record FlagDto(Long id, String indicator, String label, String severity, int points, String evidence, String status,
                          LocalDateTime firstDetectedAt, LocalDateTime lastDetectedAt, String reviewedBy,
                          LocalDateTime reviewedAt) {
        public static FlagDto of(RiskFlag f) {
            return new FlagDto(f.getId(), f.getIndicator().name(), f.getIndicator().label(), f.getSeverity().name(), f.getPoints(),
                    f.getEvidence(), f.getStatus().name(), f.getFirstDetectedAt(), f.getLastDetectedAt(),
                    f.getReviewedBy() == null ? null : f.getReviewedBy().getFullName(), f.getReviewedAt());
        }
    }

    /** One row of the Trust & Safety queue. The priority orders the queue; it is not a verdict. */
    public record AccountRisk(Long userId, String name, String rollNumber, String avatarUrl, String department, String status,
                              String trustCategory, String verificationStatus, int score, String priority, long complaints,
                              long failedDeals, List<String> reasons, AuditEntry lastAction) {
    }

    public static String priorityOf(int score) {
        if (score <= 0) {
            return "NONE";
        }
        return score < 25 ? "LOW" : score < 50 ? "ELEVATED" : "HIGH";
    }

    public record ScanResult(int raised, int updated, int cleared, int accountsWithSignals) {
    }

    /** An admin decision about an account. {@code days} is used by the restrictions. */
    public record ActionRequest(@NotNull AdminAction.Type action, String reason, Integer days) {
    }

    public record ReasonRequest(String reason) {
    }
}
