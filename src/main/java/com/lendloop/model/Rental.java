package com.lendloop.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * A free loan or paid rental (table rental_transactions, read through v_rental_details):
 * agreed dates and money, pickup and return times, late fee and deposit settlement.
 */
public class Rental {

    private int id;
    private int itemId;
    private int renterId;
    private Integer negotiationId;
    private Integer offerId;
    private ListingType kind = ListingType.FREE;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal rentalCharge = BigDecimal.ZERO;
    private BigDecimal securityDeposit = BigDecimal.ZERO;
    private BigDecimal lateFeeDaily = BigDecimal.ZERO;
    private BigDecimal lateFeeCharged = BigDecimal.ZERO;
    private BigDecimal depositDeduction = BigDecimal.ZERO;
    private String deductionReason;
    private DepositStatus depositStatus = DepositStatus.NONE;
    private RentalStatus status = RentalStatus.AWAITING_PICKUP;
    private LocalDateTime pickedUpAt;
    private LocalDateTime returnedAt;
    private String returnNote;
    private Integer cancelledBy;
    private String cancelReason;
    private LocalDateTime createdAt;

    // Joined display data
    private String itemTitle;
    private String imagePath;
    private ItemStatus itemStatus;
    private String categoryName;
    private String categoryColor;
    private String categoryIcon;
    private int ownerId;
    private String ownerName;
    private String ownerAvatar;
    private String renterName;
    private String renterAvatar;
    private boolean overdue;
    private boolean renterReviewed;
    private boolean ownerReviewed;
    /** Sum of this rental's payments the renter still has to make. */
    private BigDecimal amountDue = BigDecimal.ZERO;

    public RentalState getState() {
        switch (status) {
            case AWAITING_PICKUP:
                return RentalState.AWAITING_PICKUP;
            case ACTIVE:
                return isOverdue() ? RentalState.OVERDUE : RentalState.ACTIVE;
            case RETURNED:
                return RentalState.RETURNED;
            default:
                return RentalState.CANCELLED;
        }
    }

    public boolean isOverdue() {
        return overdue || (status == RentalStatus.ACTIVE && endDate != null && endDate.isBefore(LocalDate.now()));
    }

    public boolean isPaid() {
        return kind == ListingType.RENT;
    }

    public long getDaysRemaining() {
        return ChronoUnit.DAYS.between(LocalDate.now(), endDate);
    }

    public long getTotalDays() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    /** Days late if returned on the given date (0 when on time). */
    public long lateDays(LocalDate returnDate) {
        return Math.max(0, ChronoUnit.DAYS.between(endDate, returnDate));
    }

    public double getProgress() {
        long total = ChronoUnit.DAYS.between(startDate, endDate.plusDays(1));
        long used = ChronoUnit.DAYS.between(startDate, LocalDate.now().plusDays(1));
        if (total <= 0) {
            return 1;
        }
        return Math.max(0, Math.min(1, used / (double) total));
    }

    public boolean wasReturnedLate() {
        return returnedAt != null && returnedAt.toLocalDate().isAfter(endDate);
    }

    public boolean isRenter(int userId) {
        return renterId == userId;
    }

    public boolean isOwner(int userId) {
        return ownerId == userId;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getItemId() {
        return itemId;
    }

    public void setItemId(int itemId) {
        this.itemId = itemId;
    }

    public int getRenterId() {
        return renterId;
    }

    public void setRenterId(int renterId) {
        this.renterId = renterId;
    }

    public Integer getNegotiationId() {
        return negotiationId;
    }

    public void setNegotiationId(Integer negotiationId) {
        this.negotiationId = negotiationId;
    }

    public Integer getOfferId() {
        return offerId;
    }

    public void setOfferId(Integer offerId) {
        this.offerId = offerId;
    }

    public ListingType getKind() {
        return kind;
    }

    public void setKind(ListingType kind) {
        this.kind = kind;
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

    public BigDecimal getRentalCharge() {
        return rentalCharge;
    }

    public void setRentalCharge(BigDecimal rentalCharge) {
        this.rentalCharge = rentalCharge;
    }

    public BigDecimal getSecurityDeposit() {
        return securityDeposit;
    }

    public void setSecurityDeposit(BigDecimal securityDeposit) {
        this.securityDeposit = securityDeposit;
    }

    public BigDecimal getLateFeeDaily() {
        return lateFeeDaily;
    }

    public void setLateFeeDaily(BigDecimal lateFeeDaily) {
        this.lateFeeDaily = lateFeeDaily;
    }

    public BigDecimal getLateFeeCharged() {
        return lateFeeCharged;
    }

    public void setLateFeeCharged(BigDecimal lateFeeCharged) {
        this.lateFeeCharged = lateFeeCharged;
    }

    public BigDecimal getDepositDeduction() {
        return depositDeduction;
    }

    public void setDepositDeduction(BigDecimal depositDeduction) {
        this.depositDeduction = depositDeduction;
    }

    public String getDeductionReason() {
        return deductionReason;
    }

    public void setDeductionReason(String deductionReason) {
        this.deductionReason = deductionReason;
    }

    public DepositStatus getDepositStatus() {
        return depositStatus;
    }

    public void setDepositStatus(DepositStatus depositStatus) {
        this.depositStatus = depositStatus;
    }

    public RentalStatus getStatus() {
        return status;
    }

    public void setStatus(RentalStatus status) {
        this.status = status;
    }

    public LocalDateTime getPickedUpAt() {
        return pickedUpAt;
    }

    public void setPickedUpAt(LocalDateTime pickedUpAt) {
        this.pickedUpAt = pickedUpAt;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public void setReturnedAt(LocalDateTime returnedAt) {
        this.returnedAt = returnedAt;
    }

    public String getReturnNote() {
        return returnNote;
    }

    public void setReturnNote(String returnNote) {
        this.returnNote = returnNote;
    }

    public Integer getCancelledBy() {
        return cancelledBy;
    }

    public void setCancelledBy(Integer cancelledBy) {
        this.cancelledBy = cancelledBy;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getItemTitle() {
        return itemTitle;
    }

    public void setItemTitle(String itemTitle) {
        this.itemTitle = itemTitle;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public ItemStatus getItemStatus() {
        return itemStatus;
    }

    public void setItemStatus(ItemStatus itemStatus) {
        this.itemStatus = itemStatus;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCategoryColor() {
        return categoryColor;
    }

    public void setCategoryColor(String categoryColor) {
        this.categoryColor = categoryColor;
    }

    public String getCategoryIcon() {
        return categoryIcon;
    }

    public void setCategoryIcon(String categoryIcon) {
        this.categoryIcon = categoryIcon;
    }

    public int getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(int ownerId) {
        this.ownerId = ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getOwnerAvatar() {
        return ownerAvatar;
    }

    public void setOwnerAvatar(String ownerAvatar) {
        this.ownerAvatar = ownerAvatar;
    }

    public String getRenterName() {
        return renterName;
    }

    public void setRenterName(String renterName) {
        this.renterName = renterName;
    }

    public String getRenterAvatar() {
        return renterAvatar;
    }

    public void setRenterAvatar(String renterAvatar) {
        this.renterAvatar = renterAvatar;
    }

    public void setOverdue(boolean overdue) {
        this.overdue = overdue;
    }

    public boolean isRenterReviewed() {
        return renterReviewed;
    }

    public void setRenterReviewed(boolean renterReviewed) {
        this.renterReviewed = renterReviewed;
    }

    public boolean isOwnerReviewed() {
        return ownerReviewed;
    }

    public void setOwnerReviewed(boolean ownerReviewed) {
        this.ownerReviewed = ownerReviewed;
    }

    public BigDecimal getAmountDue() {
        return amountDue;
    }

    public void setAmountDue(BigDecimal amountDue) {
        this.amountDue = amountDue == null ? BigDecimal.ZERO : amountDue;
    }
}
