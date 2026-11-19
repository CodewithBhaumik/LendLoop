package com.lendloop.utils;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for hashing, validation and QR utilities (no database needed). */
class UtilsTest {

    @Test
    void passwordHashVerifiesOnlyTheRightPassword() {
        String hash = PasswordUtil.hash("Student@123".toCharArray());
        assertTrue(hash.startsWith("pbkdf2_sha512$210000$"));
        assertTrue(PasswordUtil.verify("Student@123".toCharArray(), hash));
        assertFalse(PasswordUtil.verify("student@123".toCharArray(), hash));
        assertFalse(PasswordUtil.verify("Student@123".toCharArray(), "garbage"));
    }

    @Test
    void samePasswordGetsDifferentSalts() {
        assertNotEquals(PasswordUtil.hash("Secret123".toCharArray()), PasswordUtil.hash("Secret123".toCharArray()));
    }

    @Test
    void collegeEmailValidation() {
        assertTrue(ValidationUtil.isCollegeEmail("aarav.sharma@thapar.edu"));
        assertTrue(ValidationUtil.isCollegeEmail("  Aarav.Sharma@THAPAR.edu "));
        assertTrue(ValidationUtil.isCollegeEmail("someone@cse.thapar.edu"));
        assertFalse(ValidationUtil.isCollegeEmail("aarav@gmail.com"));
        assertFalse(ValidationUtil.isCollegeEmail("aarav@notthapar.edu"));
        assertFalse(ValidationUtil.isCollegeEmail("not-an-email"));
    }

    @Test
    void passwordRules() {
        assertNotNull(ValidationUtil.passwordProblem("short1".toCharArray()));
        assertNotNull(ValidationUtil.passwordProblem("onlyletters".toCharArray()));
        assertNull(ValidationUtil.passwordProblem("letters123".toCharArray()));
        assertTrue(ValidationUtil.passwordStrength("Str0ng!Passw0rd".toCharArray()) >= 3);
        assertTrue(ValidationUtil.passwordStrength("abc".toCharArray()) <= 1);
    }

    @Test
    void qrCodeRoundTrip() {
        String payload = "LENDLOOP:PICKUP:K7QX2MPA9DHT";
        for (int size : new int[]{180, 320, 640}) {
            BufferedImage image = QrUtil.render(payload, size);
            assertEquals(payload, QrUtil.decode(image).orElse(null), "decode at " + size + "px");
        }
    }

    @Test
    void dateTexts() {
        assertEquals("Due today", DateUtil.dueText(java.time.LocalDate.now()));
        assertEquals("Due tomorrow", DateUtil.dueText(java.time.LocalDate.now().plusDays(1)));
        assertEquals("Overdue by 3 days", DateUtil.dueText(java.time.LocalDate.now().minusDays(3)));
    }

    @Test
    void rupeeFormattingUsesIndianGrouping() {
        assertEquals("₹1,500", Money.format(1500));
        assertEquals("₹1,25,000", Money.format(125000));
        assertEquals("₹99", Money.format(99));
        assertEquals("₹1,249.50", Money.format(new BigDecimal("1249.5")));
        assertEquals(new BigDecimal("1500.00"), Money.parse("₹ 1,500"));
        assertNull(Money.parse("-5"));
        assertNull(Money.parse("12.345"));
        assertEquals("1500", Money.plain(new BigDecimal("1500.00")));
        assertEquals(-17, Money.percentDiff(new BigDecimal("1250"), new BigDecimal("1500")));
    }

    @Test
    void rentalPricingUsesTheCheapestCombination() {
        BigDecimal daily = new BigDecimal("80");
        BigDecimal weekly = new BigDecimal("400");
        assertEquals(new BigDecimal("640.00"), RentalPricing.cost(daily, weekly, 10));
        assertEquals(new BigDecimal("400.00"), RentalPricing.cost(daily, weekly, 6));
        assertEquals(new BigDecimal("240.00"), RentalPricing.cost(daily, null, 3));
        assertEquals(new BigDecimal("150.00"), RentalPricing.lateFee(new BigDecimal("50"), 3));
        java.time.LocalDate d = java.time.LocalDate.of(2026, 1, 10);
        assertEquals(3, RentalPricing.days(d, d.plusDays(2)));
        assertEquals(2, RentalPricing.lateDays(d, d.plusDays(2)));
        assertEquals(0, RentalPricing.lateDays(d, d));
        assertEquals("1 week × ₹400 + 3 days × ₹80", RentalPricing.breakdown(daily, weekly, 10));
        assertEquals("1 week × ₹400", RentalPricing.breakdown(daily, weekly, 6));
    }

    @Test
    void rollNumbersAndPhones() {
        assertTrue(ValidationUtil.isValidRollNumber("DEMO21001"));
        assertTrue(ValidationUtil.isValidRollNumber(" 1021 0300 1 "));
        assertFalse(ValidationUtil.isValidRollNumber("ab"));
        assertFalse(ValidationUtil.isValidRollNumber("roll#123"));
        assertEquals("1021 03001".replace(" ", ""), ValidationUtil.normalizeRollNumber("1021 03001"));
        assertEquals("9876543210", ValidationUtil.phoneDigits("+91 98765-43210"));
    }
}
