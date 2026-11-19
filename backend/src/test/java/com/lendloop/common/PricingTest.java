package com.lendloop.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Rent calculation, late fees and rupee formatting. */
class PricingTest {

    @Test
    void rentUsesTheCheapestCombinationOfWeeksAndDays() {
        BigDecimal daily = new BigDecimal("80");
        BigDecimal weekly = new BigDecimal("400");
        assertThat(RentalPricing.cost(daily, weekly, 10)).isEqualByComparingTo("640");   // 1 week + 3 days
        assertThat(RentalPricing.cost(daily, weekly, 6)).isEqualByComparingTo("400");    // a whole week is cheaper than 6 days
        assertThat(RentalPricing.cost(daily, null, 3)).isEqualByComparingTo("240");
        assertThat(RentalPricing.breakdown(daily, weekly, 10)).isEqualTo("1 week × ₹400 + 3 days × ₹80");
        assertThat(RentalPricing.breakdown(daily, weekly, 6)).isEqualTo("1 week × ₹400");
    }

    @Test
    void lateFeesCountWholeDaysAfterTheDueDate() {
        LocalDate due = LocalDate.of(2026, 1, 10);
        assertThat(RentalPricing.days(due, due.plusDays(2))).isEqualTo(3);
        assertThat(RentalPricing.lateDays(due, due.plusDays(2))).isEqualTo(2);
        assertThat(RentalPricing.lateDays(due, due)).isZero();
        assertThat(RentalPricing.lateFee(new BigDecimal("50"), 3)).isEqualByComparingTo("150");
    }

    @Test
    void rupeesUseIndianDigitGrouping() {
        assertThat(Money.format(1500)).isEqualTo("₹1,500");
        assertThat(Money.format(125000)).isEqualTo("₹1,25,000");
        assertThat(Money.format(new BigDecimal("1249.5"))).isEqualTo("₹1,249.50");
        assertThat(Money.parse("₹ 1,500")).isEqualByComparingTo("1500");
        assertThat(Money.parse("-5")).isNull();
        assertThat(Money.percentDiff(new BigDecimal("1250"), new BigDecimal("1500"))).isEqualTo(-17);
    }
}
