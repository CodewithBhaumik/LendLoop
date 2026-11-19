package com.lendloop.model;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A listing: the item a student offers and the terms - free loan, rental (daily/weekly
 * rate, deposit, duration) or sale (price, negotiable or fixed).
 */
public class Item {

    private int id;
    private int ownerId;
    private int categoryId;
    private String title;
    private String description;
    private ItemCondition condition = ItemCondition.GOOD;
    private ListingType listingType = ListingType.FREE;
    private BigDecimal salePrice;
    private BigDecimal rentDaily;
    private BigDecimal rentWeekly;
    private BigDecimal securityDeposit = BigDecimal.ZERO;
    private BigDecimal lateFeeDaily = BigDecimal.ZERO;
    private int minDays = 1;
    private int maxDays = 7;
    private boolean negotiable = true;
    private Integer pickupLocationId;
    private String pickupLocationName;
    private String pickupNote;
    private String borrowingTerms;
    private String imagePath;
    private ItemStatus status = ItemStatus.AVAILABLE;
    private String removedReason;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Joined, read-only display data
    private String ownerName;
    private String ownerAvatar;
    private String ownerDepartment;
    private boolean ownerVerified;
    private double ownerRating;
    private int ownerReviewCount;
    private String categoryName;
    private String categoryIcon;
    private String categoryColor;
    /** Due date of the booking currently holding the item, or null when it is free right now. */
    private LocalDate busyUntil;
    private int timesDealt;
    private int openOffers;
    private int viewCount;
    private int saveCount;
    private boolean savedByMe;

    public boolean isAvailableNow() {
        return status == ItemStatus.AVAILABLE && busyUntil == null;
    }

    /** The headline price: sale price, daily rent, or zero for free listings. */
    public BigDecimal getHeadlinePrice() {
        switch (listingType) {
            case SALE:
                return salePrice;
            case RENT:
                return rentDaily;
            default:
                return BigDecimal.ZERO;
        }
    }

    public boolean hasDeposit() {
        return securityDeposit != null && securityDeposit.signum() > 0;
    }

    /** "Hostel J · Room 214" style pickup text. */
    public String getPickupLocation() {
        if (pickupLocationName == null) {
            return pickupNote == null ? "On campus" : pickupNote;
        }
        return pickupNote == null || pickupNote.isBlank() ? pickupLocationName : pickupLocationName + " · " + pickupNote;
    }

    public Color getCategoryColorValue() {
        return categoryColor == null ? new Color(0x6366F1) : Color.decode(categoryColor);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(int ownerId) {
        this.ownerId = ownerId;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(int categoryId) {
        this.categoryId = categoryId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public void setCondition(ItemCondition condition) {
        this.condition = condition;
    }

    public ListingType getListingType() {
        return listingType;
    }

    public void setListingType(ListingType listingType) {
        this.listingType = listingType;
    }

    public BigDecimal getSalePrice() {
        return salePrice;
    }

    public void setSalePrice(BigDecimal salePrice) {
        this.salePrice = salePrice;
    }

    public BigDecimal getRentDaily() {
        return rentDaily;
    }

    public void setRentDaily(BigDecimal rentDaily) {
        this.rentDaily = rentDaily;
    }

    public BigDecimal getRentWeekly() {
        return rentWeekly;
    }

    public void setRentWeekly(BigDecimal rentWeekly) {
        this.rentWeekly = rentWeekly;
    }

    public BigDecimal getSecurityDeposit() {
        return securityDeposit;
    }

    public void setSecurityDeposit(BigDecimal securityDeposit) {
        this.securityDeposit = securityDeposit == null ? BigDecimal.ZERO : securityDeposit;
    }

    public BigDecimal getLateFeeDaily() {
        return lateFeeDaily;
    }

    public void setLateFeeDaily(BigDecimal lateFeeDaily) {
        this.lateFeeDaily = lateFeeDaily == null ? BigDecimal.ZERO : lateFeeDaily;
    }

    public int getMinDays() {
        return minDays;
    }

    public void setMinDays(int minDays) {
        this.minDays = minDays;
    }

    public int getMaxDays() {
        return maxDays;
    }

    public void setMaxDays(int maxDays) {
        this.maxDays = maxDays;
    }

    public boolean isNegotiable() {
        return negotiable;
    }

    public void setNegotiable(boolean negotiable) {
        this.negotiable = negotiable;
    }

    public Integer getPickupLocationId() {
        return pickupLocationId;
    }

    public void setPickupLocationId(Integer pickupLocationId) {
        this.pickupLocationId = pickupLocationId;
    }

    public String getPickupLocationName() {
        return pickupLocationName;
    }

    public void setPickupLocationName(String pickupLocationName) {
        this.pickupLocationName = pickupLocationName;
    }

    public String getPickupNote() {
        return pickupNote;
    }

    public void setPickupNote(String pickupNote) {
        this.pickupNote = pickupNote;
    }

    public String getBorrowingTerms() {
        return borrowingTerms;
    }

    public void setBorrowingTerms(String borrowingTerms) {
        this.borrowingTerms = borrowingTerms;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public ItemStatus getStatus() {
        return status;
    }

    public void setStatus(ItemStatus status) {
        this.status = status;
    }

    public String getRemovedReason() {
        return removedReason;
    }

    public void setRemovedReason(String removedReason) {
        this.removedReason = removedReason;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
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

    public String getOwnerDepartment() {
        return ownerDepartment;
    }

    public void setOwnerDepartment(String ownerDepartment) {
        this.ownerDepartment = ownerDepartment;
    }

    public boolean isOwnerVerified() {
        return ownerVerified;
    }

    public void setOwnerVerified(boolean ownerVerified) {
        this.ownerVerified = ownerVerified;
    }

    public double getOwnerRating() {
        return ownerRating;
    }

    public void setOwnerRating(double ownerRating) {
        this.ownerRating = ownerRating;
    }

    public int getOwnerReviewCount() {
        return ownerReviewCount;
    }

    public void setOwnerReviewCount(int ownerReviewCount) {
        this.ownerReviewCount = ownerReviewCount;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCategoryIcon() {
        return categoryIcon;
    }

    public void setCategoryIcon(String categoryIcon) {
        this.categoryIcon = categoryIcon;
    }

    public String getCategoryColor() {
        return categoryColor;
    }

    public void setCategoryColor(String categoryColor) {
        this.categoryColor = categoryColor;
    }

    public LocalDate getBusyUntil() {
        return busyUntil;
    }

    public void setBusyUntil(LocalDate busyUntil) {
        this.busyUntil = busyUntil;
    }

    public int getTimesDealt() {
        return timesDealt;
    }

    public void setTimesDealt(int timesDealt) {
        this.timesDealt = timesDealt;
    }

    public int getOpenOffers() {
        return openOffers;
    }

    public void setOpenOffers(int openOffers) {
        this.openOffers = openOffers;
    }

    public int getViewCount() {
        return viewCount;
    }

    public void setViewCount(int viewCount) {
        this.viewCount = viewCount;
    }

    public int getSaveCount() {
        return saveCount;
    }

    public void setSaveCount(int saveCount) {
        this.saveCount = saveCount;
    }

    public boolean isSavedByMe() {
        return savedByMe;
    }

    public void setSavedByMe(boolean savedByMe) {
        this.savedByMe = savedByMe;
    }
}
