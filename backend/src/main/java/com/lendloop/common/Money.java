package com.lendloop.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Indian-rupee amounts. Values are kept as {@link BigDecimal} with two decimals (never
 * double) so totals, deposits and late fees add up exactly.
 */
public final class Money {

    public static final String SYMBOL = "₹";
    public static final BigDecimal MAX = new BigDecimal("9999999.99");

    private Money() {
    }

    public static BigDecimal of(long rupees) {
        return BigDecimal.valueOf(rupees).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal of(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    /** "₹1,500" or "₹1,249.50" with Indian digit grouping (₹1,25,000). */
    public static String format(BigDecimal value) {
        if (value == null) {
            return "-";
        }
        BigDecimal v = value.setScale(2, RoundingMode.HALF_UP);
        boolean negative = v.signum() < 0;
        v = v.abs();
        String whole = v.toBigInteger().toString();
        int paise = v.remainder(BigDecimal.ONE).movePointRight(2).intValue();
        StringBuilder grouped = new StringBuilder();
        int len = whole.length();
        if (len <= 3) {
            grouped.append(whole);
        } else {
            String head = whole.substring(0, len - 3);
            String tail = whole.substring(len - 3);
            StringBuilder h = new StringBuilder();
            for (int i = head.length(); i > 0; i -= 2) {
                int start = Math.max(0, i - 2);
                h.insert(0, head.substring(start, i));
                if (start > 0) {
                    h.insert(0, ',');
                }
            }
            grouped.append(h).append(',').append(tail);
        }
        String text = SYMBOL + grouped + (paise == 0 ? "" : String.format(".%02d", paise));
        return negative ? "-" + text : text;
    }

    public static String format(long rupees) {
        return format(BigDecimal.valueOf(rupees));
    }

    /** Parses user input such as "1,500", "₹ 1500" or "1499.5". Returns null when it is not a valid amount. */
    public static BigDecimal parse(String text) {
        if (text == null) {
            return null;
        }
        String cleaned = text.replace(SYMBOL, "").replace(",", "").replace("Rs.", "").replace("Rs", "").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(cleaned);
            if (value.scale() > 2 || value.signum() < 0 || value.compareTo(MAX) > 0) {
                return null;
            }
            return value.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Whole-number text for input fields: 1500.00 becomes "1500", 99.50 stays "99.50". */
    public static String plain(BigDecimal value) {
        if (value == null) {
            return "";
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() <= 0 ? stripped.toBigInteger().toString() : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Percentage difference of {@code value} from {@code reference}, rounded (e.g. -17 for 17% lower). */
    public static int percentDiff(BigDecimal value, BigDecimal reference) {
        if (value == null || reference == null || reference.signum() == 0) {
            return 0;
        }
        return value.subtract(reference).multiply(BigDecimal.valueOf(100))
                .divide(reference, 0, RoundingMode.HALF_UP).intValue();
    }
}
