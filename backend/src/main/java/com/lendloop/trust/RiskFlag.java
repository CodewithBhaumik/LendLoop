package com.lendloop.trust;

import com.lendloop.user.User;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * One explainable risk signal for an account, with the evidence that raised it. Flags only
 * order the human review queue; an admin decides what, if anything, to do.
 */
@Entity
@Table(name = "risk_flags")
public class RiskFlag {

    public enum Indicator {
        MULTIPLE_COMPLAINTS("Multiple complaints"),
        FAILED_TRANSACTIONS("Failed or disputed deals"),
        EXCESSIVE_CANCELLATIONS("Excessive cancellations"),
        DUPLICATE_LISTINGS("Suspicious duplicate listings"),
        NON_RETURNS("Repeated late or missing returns"),
        RATING_MANIPULATION("Possible rating manipulation"),
        SHARED_REGISTRATION_DETAILS("Details shared with other accounts"),
        MISLEADING_LISTINGS("Reports of fake or misleading listings");

        private final String label;

        Indicator(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum Severity { LOW, MEDIUM, HIGH }

    /** OPEN and REVIEWED flags count towards the score; DISMISSED and CLEARED ones do not. */
    public enum Status { OPEN, REVIEWED, DISMISSED, CLEARED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @Enumerated(EnumType.STRING)
    private Indicator indicator;
    @Enumerated(EnumType.STRING)
    private Severity severity;
    private int points;
    private String evidence;
    @Enumerated(EnumType.STRING)
    private Status status = Status.OPEN;
    private LocalDateTime firstDetectedAt = LocalDateTime.now();
    private LocalDateTime lastDetectedAt = LocalDateTime.now();
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;
    private LocalDateTime reviewedAt;

    protected RiskFlag() {
    }

    public RiskFlag(User user, Indicator indicator, Severity severity, int points, String evidence) {
        this.user = user;
        this.indicator = indicator;
        this.severity = severity;
        this.points = points;
        this.evidence = evidence;
    }

    public boolean counts() {
        return status == Status.OPEN || status == Status.REVIEWED;
    }

    /** New evidence for the same signal; {@code reopen} puts a dismissed/cleared flag back in the queue. */
    public void refresh(Severity newSeverity, int newPoints, String newEvidence, boolean reopen) {
        this.severity = newSeverity;
        this.points = newPoints;
        this.evidence = newEvidence;
        this.lastDetectedAt = LocalDateTime.now();
        if (reopen) {
            this.status = Status.OPEN;
            this.reviewedBy = null;
            this.reviewedAt = null;
        }
    }

    public void clear() {
        if (counts()) {
            status = Status.CLEARED;
            lastDetectedAt = LocalDateTime.now();
        }
    }

    public void review(Status newStatus, User admin) {
        this.status = newStatus;
        this.reviewedBy = admin;
        this.reviewedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Indicator getIndicator() { return indicator; }
    public Severity getSeverity() { return severity; }
    public int getPoints() { return points; }
    public String getEvidence() { return evidence; }
    public Status getStatus() { return status; }
    public LocalDateTime getFirstDetectedAt() { return firstDetectedAt; }
    public LocalDateTime getLastDetectedAt() { return lastDetectedAt; }
    public User getReviewedBy() { return reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
}
