package com.lendloop.complaint;

import com.lendloop.deal.Rental;
import com.lendloop.deal.Sale;
import com.lendloop.listing.Listing;
import com.lendloop.negotiation.Negotiation;
import com.lendloop.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * A complaint / dispute case filed by a student. Admins review the evidence and record a
 * resolution; filing a complaint never penalises the reported student by itself.
 */
@Entity
@Table(name = "complaints")
public class Complaint {

    public enum Category {
        FAKE_LISTING(Priority.HIGH), MISLEADING_DESCRIPTION(Priority.MEDIUM), NON_RETURN(Priority.HIGH),
        DAMAGED_ITEM(Priority.MEDIUM), PAYMENT_DISPUTE(Priority.HIGH), FRAUDULENT_ACCOUNT(Priority.HIGH),
        HARASSMENT(Priority.HIGH), OTHER(Priority.LOW);

        private final Priority defaultPriority;

        Category(Priority defaultPriority) {
            this.defaultPriority = defaultPriority;
        }

        public Priority defaultPriority() {
            return defaultPriority;
        }

        /** Problems with the money or the item of one specific deal. */
        public boolean isDealDispute() {
            return this == NON_RETURN || this == DAMAGED_ITEM || this == PAYMENT_DISPUTE;
        }
    }

    public enum Status {
        OPEN, UNDER_REVIEW, AWAITING_INFO, RESOLVED, DISMISSED;

        public boolean isOpen() {
            return this == OPEN || this == UNDER_REVIEW || this == AWAITING_INFO;
        }
    }

    public enum Priority { LOW, MEDIUM, HIGH }

    public enum Outcome { UPHELD, NOT_UPHELD }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complainant_id")
    private User complainant;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_user_id")
    private User reportedUser;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    private Sale sale;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "negotiation_id")
    private Negotiation negotiation;
    @Enumerated(EnumType.STRING)
    private Category category;
    private String description;
    @Enumerated(EnumType.STRING)
    private Status status = Status.OPEN;
    @Enumerated(EnumType.STRING)
    private Priority priority;
    @Enumerated(EnumType.STRING)
    private Outcome outcome;
    private String resolutionNotes;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_admin_id")
    private User assignedAdmin;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();
    private LocalDateTime resolvedAt;

    protected Complaint() {
    }

    public Complaint(User complainant, User reportedUser, Listing listing, Rental rental, Sale sale, Negotiation negotiation,
                     Category category, String description) {
        this.complainant = complainant;
        this.reportedUser = reportedUser;
        this.listing = listing;
        this.rental = rental;
        this.sale = sale;
        this.negotiation = negotiation;
        this.category = category;
        this.description = description;
        this.priority = category.defaultPriority();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /** Case number shown to students and admins, e.g. "CASE-0042". */
    public String getCaseNumber() {
        return caseNumber(id);
    }

    public static String caseNumber(Long id) {
        return String.format("CASE-%04d", id);
    }

    /** The deal this case is about, e.g. "Rental #12", or null. */
    public String getDealReference() {
        if (rental != null) {
            return "Rental #" + rental.getId();
        }
        if (sale != null) {
            return "Sale #" + sale.getId();
        }
        return negotiation != null ? "Chat #" + negotiation.getId() : null;
    }

    public void moveTo(Status newStatus, User admin) {
        this.status = newStatus;
        if (admin != null) {
            this.assignedAdmin = admin;
        }
    }

    public void close(Status finalStatus, Outcome result, String notes, User admin) {
        this.status = finalStatus;
        this.outcome = result;
        this.resolutionNotes = notes;
        this.assignedAdmin = admin;
        this.resolvedAt = LocalDateTime.now();
    }

    public boolean isReported(User user) {
        return reportedUser != null && reportedUser.getId().equals(user.getId());
    }

    public Long getId() { return id; }
    public User getComplainant() { return complainant; }
    public User getReportedUser() { return reportedUser; }
    public Listing getListing() { return listing; }
    public Rental getRental() { return rental; }
    public Sale getSale() { return sale; }
    public Negotiation getNegotiation() { return negotiation; }
    public Category getCategory() { return category; }
    public String getDescription() { return description; }
    public Status getStatus() { return status; }
    public Priority getPriority() { return priority; }
    public Outcome getOutcome() { return outcome; }
    public String getResolutionNotes() { return resolutionNotes; }
    public User getAssignedAdmin() { return assignedAdmin; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
}
