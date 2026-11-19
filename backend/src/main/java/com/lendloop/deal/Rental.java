package com.lendloop.deal;

import com.lendloop.listing.Listing;
import com.lendloop.negotiation.Negotiation;
import com.lendloop.negotiation.Offer;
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

/** A free loan or paid rental: agreed dates and money, pickup and return, deposit and late fee. */
@Entity
@Table(name = "rentals")
public class Rental {

    public enum Kind { FREE, RENT }

    public enum Status { AWAITING_PICKUP, ACTIVE, RETURNED, CANCELLED }

    public enum DepositStatus { NONE, PENDING, HELD, REFUNDED, PARTIALLY_REFUNDED, FORFEITED, DISPUTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "renter_id")
    private User renter;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "negotiation_id")
    private Negotiation negotiation;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "offer_id")
    private Offer offer;
    @Enumerated(EnumType.STRING)
    private Kind kind;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal rentalCharge = BigDecimal.ZERO;
    private BigDecimal securityDeposit = BigDecimal.ZERO;
    private BigDecimal lateFeeDaily = BigDecimal.ZERO;
    private BigDecimal lateFeeCharged = BigDecimal.ZERO;
    private BigDecimal depositDeduction = BigDecimal.ZERO;
    private String deductionReason;
    @Enumerated(EnumType.STRING)
    private DepositStatus depositStatus = DepositStatus.NONE;
    @Enumerated(EnumType.STRING)
    private Status status = Status.AWAITING_PICKUP;
    private LocalDateTime pickedUpAt;
    private LocalDateTime returnedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private User cancelledBy;
    private String cancelReason;
    private LocalDateTime reminderSentAt;
    private LocalDateTime overdueNotifiedAt;
    @Column(updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Rental() {
    }

    public Rental(Listing listing, User renter, Negotiation negotiation, Offer offer, LocalDate startDate, LocalDate endDate,
                  BigDecimal rentalCharge) {
        this.listing = listing;
        this.renter = renter;
        this.negotiation = negotiation;
        this.offer = offer;
        this.kind = listing.getType() == Listing.Type.RENT ? Kind.RENT : Kind.FREE;
        this.startDate = startDate;
        this.endDate = endDate;
        this.rentalCharge = kind == Kind.RENT ? rentalCharge : BigDecimal.ZERO;
        this.securityDeposit = listing.getSecurityDeposit();
        this.lateFeeDaily = listing.getLateFeeDaily();
        this.depositStatus = securityDeposit.signum() > 0 ? DepositStatus.PENDING : DepositStatus.NONE;
    }

    /** Overdue is calculated, never stored: still out after the end date. */
    public boolean isOverdue() {
        return status == Status.ACTIVE && endDate.isBefore(LocalDate.now());
    }

    public boolean isRenter(User user) {
        return renter.getId().equals(user.getId());
    }

    public boolean isOwner(User user) {
        return listing.getOwner().getId().equals(user.getId());
    }

    public User getOwner() {
        return listing.getOwner();
    }

    public void markPickedUp() {
        status = Status.ACTIVE;
        pickedUpAt = LocalDateTime.now();
    }

    public void markReturned(BigDecimal lateFee) {
        status = Status.RETURNED;
        returnedAt = LocalDateTime.now();
        lateFeeCharged = lateFee;
    }

    public void cancel(User by, String reason) {
        status = Status.CANCELLED;
        cancelledBy = by;
        cancelReason = reason;
        if (depositStatus == DepositStatus.PENDING) {
            depositStatus = DepositStatus.NONE;
        } else if (depositStatus == DepositStatus.HELD) {
            depositStatus = DepositStatus.REFUNDED;
        }
    }

    public void settleDeposit(BigDecimal deduction, String reason, DepositStatus result) {
        depositDeduction = deduction;
        deductionReason = reason;
        depositStatus = result;
    }

    public Long getId() { return id; }
    public Listing getListing() { return listing; }
    public User getRenter() { return renter; }
    public Negotiation getNegotiation() { return negotiation; }
    public Offer getOffer() { return offer; }
    public Kind getKind() { return kind; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public BigDecimal getRentalCharge() { return rentalCharge; }
    public BigDecimal getSecurityDeposit() { return securityDeposit; }
    public BigDecimal getLateFeeDaily() { return lateFeeDaily; }
    public BigDecimal getLateFeeCharged() { return lateFeeCharged; }
    public BigDecimal getDepositDeduction() { return depositDeduction; }
    public String getDeductionReason() { return deductionReason; }
    public DepositStatus getDepositStatus() { return depositStatus; }
    public void setDepositStatus(DepositStatus depositStatus) { this.depositStatus = depositStatus; }
    public Status getStatus() { return status; }
    public LocalDateTime getPickedUpAt() { return pickedUpAt; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
    public User getCancelledBy() { return cancelledBy; }
    public String getCancelReason() { return cancelReason; }
    public LocalDateTime getReminderSentAt() { return reminderSentAt; }
    public void setReminderSentAt(LocalDateTime t) { this.reminderSentAt = t; }
    public LocalDateTime getOverdueNotifiedAt() { return overdueNotifiedAt; }
    public void setOverdueNotifiedAt(LocalDateTime t) { this.overdueNotifiedAt = t; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
