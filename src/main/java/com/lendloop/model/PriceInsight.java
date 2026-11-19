package com.lendloop.model;

import java.math.BigDecimal;

/**
 * How a listing's price compares with similar listings (same category and type).
 *
 * @param sampleSize number of comparable listings (insight is hidden below 3)
 * @param low        25th percentile
 * @param median     median price
 * @param high       75th percentile
 * @param verdict    where this listing's price falls
 */
public record PriceInsight(int sampleSize, BigDecimal low, BigDecimal median, BigDecimal high, Verdict verdict) {

    /** Comparison result. */
    public enum Verdict {
        GREAT_DEAL("Great deal"),
        FAIR("Fair price"),
        ABOVE_AVERAGE("Above typical price");

        private final String label;

        Verdict(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public boolean isUseful() {
        return sampleSize >= 3;
    }
}
