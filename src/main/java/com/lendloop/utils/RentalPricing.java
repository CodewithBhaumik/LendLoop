package com.lendloop.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Rental cost calculation. A booking is charged per started day; when the owner also set a
 * weekly rate, every full week is charged at the weekly rate and the remaining days at the
 * daily rate - but never more than paying for one extra whole week.
 *
 * <pre>
 *   daily ₹80, weekly ₹400, 10 days  ->  1 week (₹400) + 3 days (₹240) = ₹640
 *   daily ₹80, weekly ₹400,  6 days  ->  min(6 x ₹80 = ₹480, 1 week ₹400) = ₹400
 * </pre>
 */
public final class RentalPricing {

    private RentalPricing() {
    }

    /** Booked days, counting both the start and the end date. */
    public static long days(LocalDate start, LocalDate end) {
        if (start == null || end == null || end.isBefore(start)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(start, end) + 1;
    }

    /** Rent for {@code days} days at the given rates. {@code weekly} may be null. */
    public static BigDecimal cost(BigDecimal daily, BigDecimal weekly, long days) {
        if (daily == null || days <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal dailyOnly = daily.multiply(BigDecimal.valueOf(days));
        if (weekly == null || weekly.signum() <= 0) {
            return dailyOnly.setScale(2, RoundingMode.HALF_UP);
        }
        long weeks = days / 7;
        long rest = days % 7;
        BigDecimal mixed = weekly.multiply(BigDecimal.valueOf(weeks)).add(daily.multiply(BigDecimal.valueOf(rest)));
        BigDecimal roundedUp = weekly.multiply(BigDecimal.valueOf(weeks + (rest > 0 ? 1 : 0)));
        return dailyOnly.min(mixed).min(roundedUp).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal cost(BigDecimal daily, BigDecimal weekly, LocalDate start, LocalDate end) {
        return cost(daily, weekly, days(start, end));
    }

    /** Late fee for returning {@code lateDays} days after the due date. */
    public static BigDecimal lateFee(BigDecimal perDay, long lateDays) {
        if (perDay == null || lateDays <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return perDay.multiply(BigDecimal.valueOf(lateDays)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Whole days between the due date and the actual return date (0 when on time). */
    public static long lateDays(LocalDate due, LocalDate returned) {
        if (due == null || returned == null || !returned.isAfter(due)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(due, returned);
    }

    /** Human explanation of how a rent was calculated, e.g. "1 week x ₹400 + 3 days x ₹80". */
    public static String breakdown(BigDecimal daily, BigDecimal weekly, long days) {
        if (daily == null || days <= 0) {
            return "";
        }
        if (weekly == null || weekly.signum() <= 0 || days < 7 && daily.multiply(BigDecimal.valueOf(days)).compareTo(weekly) <= 0) {
            return DateUtil.days(days) + " × " + Money.format(daily);
        }
        long weeks = days / 7;
        long rest = days % 7;
        BigDecimal mixed = weekly.multiply(BigDecimal.valueOf(weeks)).add(daily.multiply(BigDecimal.valueOf(rest)));
        BigDecimal roundedUp = weekly.multiply(BigDecimal.valueOf(weeks + (rest > 0 ? 1 : 0)));
        if (rest > 0 && roundedUp.compareTo(mixed) < 0) {
            long w = weeks + 1;
            return w + (w == 1 ? " week" : " weeks") + " × " + Money.format(weekly);
        }
        String text = weeks + (weeks == 1 ? " week" : " weeks") + " × " + Money.format(weekly);
        if (rest > 0) {
            text += " + " + DateUtil.days(rest) + " × " + Money.format(daily);
        }
        return text;
    }
}
