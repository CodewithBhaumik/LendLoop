package com.lendloop.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A sale agreed through a negotiation (table sale_transactions, read via v_sale_details). */
public class Sale {

    private int id;
    private int itemId;
    private int buyerId;
    private Integer negotiationId;
    private Integer offerId;
    private BigDecimal listedPrice = BigDecimal.ZERO;
    private BigDecimal agreedPrice = BigDecimal.ZERO;
    private SaleStatus status = SaleStatus.AWAITING_HANDOFF;
    private LocalDateTime handedOverAt;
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
    private int sellerId;
    private String sellerName;
    private String sellerAvatar;
    private String buyerName;
    private String buyerAvatar;
    private PaymentStatus paymentStatus;
    private boolean buyerReviewed;
    private boolean sellerReviewed;

    public boolean isBuyer(int userId) {
        return buyerId == userId;
    }

    public boolean isSeller(int userId) {
        return sellerId == userId;
    }

    /** How much the buyer saved by bargaining. */
    public BigDecimal getSaving() {
        return listedPrice.subtract(agreedPrice).max(BigDecimal.ZERO);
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

    public BigDecimal getListedPrice() {
        return listedPrice;
    }

    public void setListedPrice(BigDecimal listedPrice) {
        this.listedPrice = listedPrice;
    }

    public BigDecimal getAgreedPrice() {
        return agreedPrice;
    }

    public void setAgreedPrice(BigDecimal agreedPrice) {
        this.agreedPrice = agreedPrice;
    }

    public SaleStatus getStatus() {
        return status;
    }

    public void setStatus(SaleStatus status) {
        this.status = status;
    }

    public LocalDateTime getHandedOverAt() {
        return handedOverAt;
    }

    public void setHandedOverAt(LocalDateTime handedOverAt) {
        this.handedOverAt = handedOverAt;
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

    public int getSellerId() {
        return sellerId;
    }

    public void setSellerId(int sellerId) {
        this.sellerId = sellerId;
    }

    public String getSellerName() {
        return sellerName;
    }

    public void setSellerName(String sellerName) {
        this.sellerName = sellerName;
    }

    public String getSellerAvatar() {
        return sellerAvatar;
    }

    public void setSellerAvatar(String sellerAvatar) {
        this.sellerAvatar = sellerAvatar;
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

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public boolean isBuyerReviewed() {
        return buyerReviewed;
    }

    public void setBuyerReviewed(boolean buyerReviewed) {
        this.buyerReviewed = buyerReviewed;
    }

    public boolean isSellerReviewed() {
        return sellerReviewed;
    }

    public void setSellerReviewed(boolean sellerReviewed) {
        this.sellerReviewed = sellerReviewed;
    }
}
