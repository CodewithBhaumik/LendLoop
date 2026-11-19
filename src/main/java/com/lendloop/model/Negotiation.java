package com.lendloop.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A conversation between an interested student and a listing owner. Messages and the
 * chain of offers / counter-offers both belong to it.
 */
public class Negotiation {

    private int id;
    private int itemId;
    private int buyerId;
    private NegotiationStatus status = NegotiationStatus.OPEN;
    private LocalDateTime lastActivityAt;
    private LocalDateTime createdAt;

    // Joined display data
    private String itemTitle;
    private String itemImage;
    private String categoryColor;
    private String categoryIcon;
    private ListingType listingType;
    private ItemStatus itemStatus;
    private BigDecimal listPrice;
    private int ownerId;
    private String ownerName;
    private String ownerAvatar;
    private String buyerName;
    private String buyerAvatar;
    private String lastMessage;
    private int unreadCount;
    private Offer pendingOffer;

    public boolean isOwner(int userId) {
        return ownerId == userId;
    }

    public boolean isParty(int userId) {
        return ownerId == userId || buyerId == userId;
    }

    public int otherParty(int userId) {
        return userId == ownerId ? buyerId : ownerId;
    }

    public String otherPartyName(int userId) {
        return userId == ownerId ? buyerName : ownerName;
    }

    public String otherPartyAvatar(int userId) {
        return userId == ownerId ? buyerAvatar : ownerAvatar;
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

    public int getBuyerId() {
        return buyerId;
    }

    public void setBuyerId(int buyerId) {
        this.buyerId = buyerId;
    }

    public NegotiationStatus getStatus() {
        return status;
    }

    public void setStatus(NegotiationStatus status) {
        this.status = status;
    }

    public LocalDateTime getLastActivityAt() {
        return lastActivityAt;
    }

    public void setLastActivityAt(LocalDateTime lastActivityAt) {
        this.lastActivityAt = lastActivityAt;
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

    public String getItemImage() {
        return itemImage;
    }

    public void setItemImage(String itemImage) {
        this.itemImage = itemImage;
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

    public ListingType getListingType() {
        return listingType;
    }

    public void setListingType(ListingType listingType) {
        this.listingType = listingType;
    }

    public ItemStatus getItemStatus() {
        return itemStatus;
    }

    public void setItemStatus(ItemStatus itemStatus) {
        this.itemStatus = itemStatus;
    }

    public BigDecimal getListPrice() {
        return listPrice;
    }

    public void setListPrice(BigDecimal listPrice) {
        this.listPrice = listPrice;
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

    public String getBuyerName() {
        return buyerName;
    }

    public void setBuyerName(String buyerName) {
        this.buyerName = buyerName;
    }

    public String getBuyerAvatar() {
        return buyerAvatar;
    }

    public void setBuyerAvatar(String buyerAvatar) {
        this.buyerAvatar = buyerAvatar;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }

    public int getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(int unreadCount) {
        this.unreadCount = unreadCount;
    }

    public Offer getPendingOffer() {
        return pendingOffer;
    }

    public void setPendingOffer(Offer pendingOffer) {
        this.pendingOffer = pendingOffer;
    }
}
