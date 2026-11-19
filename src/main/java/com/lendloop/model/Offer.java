package com.lendloop.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * One proposal in a negotiation. For sales the amount is the price; for rentals it is the
 * total rent for the requested dates; free loans use an amount of zero.
 */
public class Offer {

    private int id;
    private int negotiationId;
    private int madeBy;
    private String madeByName;
    private BigDecimal amount = BigDecimal.ZERO;
    private LocalDate startDate;
    private LocalDate endDate;
    private String message;
    private OfferStatus status = OfferStatus.PENDING;
    private Integer parentOfferId;
    private LocalDateTime expiresAt;
    private LocalDateTime respondedAt;
    private LocalDateTime createdAt;

    public boolean isPending() {
        return status == OfferStatus.PENDING;
    }

    public boolean isExpiredNow() {
        return status == OfferStatus.PENDING && expiresAt != null && expiresAt.isBefore(LocalDateTime.now());
    }

    public boolean isCounter() {
        return parentOfferId != null;
    }

    public long getDays() {
        if (startDate == null || endDate == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getNegotiationId() {
        return negotiationId;
    }

    public void setNegotiationId(int negotiationId) {
        this.negotiationId = negotiationId;
    }

    public int getMadeBy() {
        return madeBy;
    }

    public void setMadeBy(int madeBy) {
        this.madeBy = madeBy;
    }

    public String getMadeByName() {
        return madeByName;
    }

    public void setMadeByName(String madeByName) {
        this.madeByName = madeByName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public void setStatus(OfferStatus status) {
        this.status = status;
    }

    public Integer getParentOfferId() {
        return parentOfferId;
    }

    public void setParentOfferId(Integer parentOfferId) {
        this.parentOfferId = parentOfferId;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(LocalDateTime respondedAt) {
        this.respondedAt = respondedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
