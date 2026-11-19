package com.lendloop.listing;

import com.lendloop.catalog.CampusLocation;
import com.lendloop.catalog.Category;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Something a student offers to other students, and the terms: lent for free, rented out
 * (daily/weekly rate, refundable deposit, late fee) or sold (fixed or negotiable price).
 */
@Entity
@Table(name = "listings")
public class Listing {

    public enum Type {
        FREE, RENT, SALE;

        /** Free loans and rentals are booked for dates and returned; sales are not. */
        public boolean isBooking() {
            return this != SALE;
        }
    }

    /** DELETED = removed by the owner, REMOVED = taken down by an admin. Rows are never physically deleted. */
    public enum Status { AVAILABLE, PAUSED, RESERVED, SOLD, EXPIRED, DELETED, REMOVED }

    public enum Condition { NEW, LIKE_NEW, GOOD, FAIR }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;
    private String title;
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(name = "item_condition")
    private Condition condition;
    @Enumerated(EnumType.STRING)
    @Column(name = "listing_type")
    private Type type;
    private BigDecimal salePrice;
    private BigDecimal rentDaily;
    private BigDecimal rentWeekly;
    private BigDecimal securityDeposit = BigDecimal.ZERO;
    private BigDecimal lateFeeDaily = BigDecimal.ZERO;
    /** Copy of {@link #getHeadlinePrice()} kept in a column so listings can be filtered and sorted by price. */
    private BigDecimal headlinePrice = BigDecimal.ZERO;
    private int minDays = 1;
    private int maxDays = 7;
    private boolean negotiable = true;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pickup_location_id")
    private CampusLocation pickupLocation;
    private String pickupNote;
    private String terms;
    private String imagePath;
    @Enumerated(EnumType.STRING)
    private Status status = Status.AVAILABLE;
    private String removedReason;
    private LocalDateTime expiresAt;
    @Column(updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
        headlinePrice = getHeadlinePrice();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
        headlinePrice = getHeadlinePrice();
    }

    /** The price shown on cards: sale price, daily rent, or zero for free listings. */
    public BigDecimal getHeadlinePrice() {
        BigDecimal price = switch (type) {
            case SALE -> salePrice;
            case RENT -> rentDaily;
            case FREE -> BigDecimal.ZERO;
        };
        return price == null ? BigDecimal.ZERO : price;
    }

    public boolean isOwnedBy(User user) {
        return owner.getId().equals(user.getId());
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public void setOwner(User owner) { this.owner = owner; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Condition getCondition() { return condition; }
    public void setCondition(Condition condition) { this.condition = condition; }
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }
    public BigDecimal getSalePrice() { return salePrice; }
    public void setSalePrice(BigDecimal salePrice) { this.salePrice = salePrice; }
    public BigDecimal getRentDaily() { return rentDaily; }
    public void setRentDaily(BigDecimal rentDaily) { this.rentDaily = rentDaily; }
    public BigDecimal getRentWeekly() { return rentWeekly; }
    public void setRentWeekly(BigDecimal rentWeekly) { this.rentWeekly = rentWeekly; }
    public BigDecimal getSecurityDeposit() { return securityDeposit; }
    public void setSecurityDeposit(BigDecimal securityDeposit) { this.securityDeposit = securityDeposit; }
    public BigDecimal getLateFeeDaily() { return lateFeeDaily; }
    public void setLateFeeDaily(BigDecimal lateFeeDaily) { this.lateFeeDaily = lateFeeDaily; }
    public int getMinDays() { return minDays; }
    public void setMinDays(int minDays) { this.minDays = minDays; }
    public int getMaxDays() { return maxDays; }
    public void setMaxDays(int maxDays) { this.maxDays = maxDays; }
    public boolean isNegotiable() { return negotiable; }
    public void setNegotiable(boolean negotiable) { this.negotiable = negotiable; }
    public CampusLocation getPickupLocation() { return pickupLocation; }
    public void setPickupLocation(CampusLocation pickupLocation) { this.pickupLocation = pickupLocation; }
    public String getPickupNote() { return pickupNote; }
    public void setPickupNote(String pickupNote) { this.pickupNote = pickupNote; }
    public String getTerms() { return terms; }
    public void setTerms(String terms) { this.terms = terms; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getRemovedReason() { return removedReason; }
    public void setRemovedReason(String removedReason) { this.removedReason = removedReason; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
