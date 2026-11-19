package com.lendloop.model;

import java.time.LocalDateTime;

/**
 * A single-use handoff code. The customer (borrower, renter or buyer) shows it and the
 * owner scans it: PICKUP and RETURN belong to a rental, HANDOFF to a sale.
 */
public class QrVerification {

    public static final String PAYLOAD_PREFIX = "LENDLOOP";

    private int id;
    private Integer rentalId;
    private Integer saleId;
    private QrPurpose purpose;
    private String token;
    private QrStatus status;
    private LocalDateTime generatedAt;
    private LocalDateTime verifiedAt;
    private Integer verifiedBy;

    // Display data
    private String itemTitle;
    private String customerName;

    /** Text encoded in the QR image, e.g. {@code LENDLOOP:PICKUP:K7QX2MPA9DHT}. */
    public String getPayload() {
        return PAYLOAD_PREFIX + ":" + purpose.name() + ":" + token;
    }

    /** Token grouped for reading aloud or typing: K7QX-2MPA-9DHT. */
    public String getDisplayCode() {
        return formatToken(token);
    }

    public static String formatToken(String token) {
        if (token == null || token.length() != 12) {
            return token;
        }
        return token.substring(0, 4) + "-" + token.substring(4, 8) + "-" + token.substring(8);
    }

    public boolean isForSale() {
        return saleId != null;
    }

    /** "Rental #12" or "Sale #4". */
    public String getDealReference() {
        return rentalId != null ? "Rental #" + rentalId : "Sale #" + saleId;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Integer getRentalId() {
        return rentalId;
    }

    public void setRentalId(Integer rentalId) {
        this.rentalId = rentalId;
    }

    public Integer getSaleId() {
        return saleId;
    }

    public void setSaleId(Integer saleId) {
        this.saleId = saleId;
    }

    public QrPurpose getPurpose() {
        return purpose;
    }

    public void setPurpose(QrPurpose purpose) {
        this.purpose = purpose;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public QrStatus getStatus() {
        return status;
    }

    public void setStatus(QrStatus status) {
        this.status = status;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public LocalDateTime getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(LocalDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public Integer getVerifiedBy() {
        return verifiedBy;
    }

    public void setVerifiedBy(Integer verifiedBy) {
        this.verifiedBy = verifiedBy;
    }

    public String getItemTitle() {
        return itemTitle;
    }

    public void setItemTitle(String itemTitle) {
        this.itemTitle = itemTitle;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }
}
