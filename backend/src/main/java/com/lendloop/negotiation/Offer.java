package com.lendloop.negotiation;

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
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One proposal in a negotiation. Sales: the price. Rentals: the total rent for the dates.
 * Free loans: dates with an amount of zero.
 */
@Entity
@Table(name = "offers")
public class Offer {

    public enum Status { PENDING, ACCEPTED, REJECTED, COUNTERED, WITHDRAWN, EXPIRED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "negotiation_id")
    private Negotiation negotiation;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "made_by")
    private User madeBy;
    private BigDecimal amount;
    private LocalDate startDate;
    private LocalDate endDate;
    private String message;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_offer_id")
    private Offer parent;
    private LocalDateTime expiresAt;
    private LocalDateTime respondedAt;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Offer() {
    }

    public Offer(Negotiation negotiation, User madeBy, BigDecimal amount, LocalDate startDate, LocalDate endDate,
                 String message, Offer parent, LocalDateTime expiresAt) {
        this.negotiation = negotiation;
        this.madeBy = madeBy;
        this.amount = amount;
        this.startDate = startDate;
        this.endDate = endDate;
        this.message = message;
        this.parent = parent;
        this.expiresAt = expiresAt;
    }

    /** Ends a pending offer with a final status. */
    public void close(Status newStatus) {
        this.status = newStatus;
        this.respondedAt = LocalDateTime.now();
    }

    public boolean isPending() {
        return status == Status.PENDING;
    }

    public boolean isMadeBy(User user) {
        return madeBy.getId().equals(user.getId());
    }

    public Long getId() { return id; }
    public Negotiation getNegotiation() { return negotiation; }
    public User getMadeBy() { return madeBy; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getMessage() { return message; }
    public Status getStatus() { return status; }
    public Offer getParent() { return parent; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
