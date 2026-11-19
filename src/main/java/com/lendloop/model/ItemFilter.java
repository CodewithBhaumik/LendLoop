package com.lendloop.model;

import java.math.BigDecimal;

/** Search criteria for the Explore screen (all fields optional). */
public class ItemFilter {

    /** Result ordering. */
    public enum Sort {
        NEWEST("Newest first"),
        PRICE_LOW("Price: low to high"),
        PRICE_HIGH("Price: high to low"),
        POPULAR("Most popular"),
        TOP_RATED("Top-rated owners");

        private final String label;

        Sort(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private String query;
    private Integer categoryId;
    private ListingType listingType;
    private ItemCondition condition;
    private Integer locationId;
    private BigDecimal maxPrice;
    private boolean availableNowOnly;
    private boolean verifiedOwnersOnly;
    private boolean negotiableOnly;
    private Sort sort = Sort.NEWEST;
    private Integer excludeOwnerId;
    private int limit = 200;

    public String getQuery() {
        return query;
    }

    public ItemFilter setQuery(String query) {
        this.query = query;
        return this;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public ItemFilter setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public ListingType getListingType() {
        return listingType;
    }

    public ItemFilter setListingType(ListingType listingType) {
        this.listingType = listingType;
        return this;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public ItemFilter setCondition(ItemCondition condition) {
        this.condition = condition;
        return this;
    }

    public Integer getLocationId() {
        return locationId;
    }

    public ItemFilter setLocationId(Integer locationId) {
        this.locationId = locationId;
        return this;
    }

    /** Upper limit for the headline price (sale price or daily rent). */
    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public ItemFilter setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
        return this;
    }

    public boolean isAvailableNowOnly() {
        return availableNowOnly;
    }

    public ItemFilter setAvailableNowOnly(boolean availableNowOnly) {
        this.availableNowOnly = availableNowOnly;
        return this;
    }

    public boolean isVerifiedOwnersOnly() {
        return verifiedOwnersOnly;
    }

    public ItemFilter setVerifiedOwnersOnly(boolean verifiedOwnersOnly) {
        this.verifiedOwnersOnly = verifiedOwnersOnly;
        return this;
    }

    public boolean isNegotiableOnly() {
        return negotiableOnly;
    }

    public ItemFilter setNegotiableOnly(boolean negotiableOnly) {
        this.negotiableOnly = negotiableOnly;
        return this;
    }

    public Sort getSort() {
        return sort;
    }

    public ItemFilter setSort(Sort sort) {
        this.sort = sort == null ? Sort.NEWEST : sort;
        return this;
    }

    public Integer getExcludeOwnerId() {
        return excludeOwnerId;
    }

    public ItemFilter setExcludeOwnerId(Integer excludeOwnerId) {
        this.excludeOwnerId = excludeOwnerId;
        return this;
    }

    public int getLimit() {
        return limit;
    }

    public ItemFilter setLimit(int limit) {
        this.limit = limit;
        return this;
    }
}
