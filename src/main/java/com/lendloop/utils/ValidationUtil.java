package com.lendloop.utils;

import java.util.Locale;
import java.util.regex.Pattern;

/** Input validation shared by the services (server-side rules) and forms (live feedback). */
public final class ValidationUtil {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern NAME = Pattern.compile("^[\\p{L}][\\p{L} .'-]{1,99}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ()-]{7,20}$");

    private ValidationUtil() {
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.length() <= 150 && EMAIL.matcher(email.trim()).matches();
    }

    /** True when the address belongs to one of the configured college domains (subdomains allowed). */
    public static boolean isCollegeEmail(String email) {
        if (!isValidEmail(email)) {
            return false;
        }
        String domain = normalizeEmail(email).substring(email.trim().indexOf('@') + 1);
        for (String allowed : AppConfig.allowedEmailDomains()) {
            if (domain.equals(allowed) || domain.endsWith("." + allowed)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        return phone == null || phone.isBlank() || PHONE.matcher(phone.trim()).matches();
    }

    /** Returns a problem description, or null when the password is acceptable. */
    public static String passwordProblem(char[] password) {
        if (password == null || password.length < 8) {
            return "Use at least 8 characters.";
        }
        if (password.length > 64) {
            return "Use at most 64 characters.";
        }
        boolean letter = false;
        boolean digit = false;
        for (char c : password) {
            letter |= Character.isLetter(c);
            digit |= Character.isDigit(c);
        }
        if (!letter || !digit) {
            return "Include at least one letter and one number.";
        }
        return null;
    }

    /** Rough strength score from 0 (very weak) to 4 (strong), for the strength meter. */
    public static int passwordStrength(char[] password) {
        if (password == null || password.length == 0) {
            return 0;
        }
        int score = 0;
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean symbol = false;
        for (char c : password) {
            if (Character.isLowerCase(c)) {
                lower = true;
            } else if (Character.isUpperCase(c)) {
                upper = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            } else {
                symbol = true;
            }
        }
        if (password.length >= 8) {
            score++;
        }
        if (password.length >= 12) {
            score++;
        }
        int variety = (lower ? 1 : 0) + (upper ? 1 : 0) + (digit ? 1 : 0) + (symbol ? 1 : 0);
        if (variety >= 3) {
            score++;
        }
        if (variety == 4) {
            score++;
        }
        return Math.min(4, password.length < 8 ? Math.min(score, 1) : score);
    }

    /** Upper-case, trimmed roll number with inner spaces removed. */
    public static String normalizeRollNumber(String roll) {
        return roll == null ? "" : roll.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** Checks a roll number against the configurable rule in app.properties. */
    public static boolean isValidRollNumber(String roll) {
        String normalized = normalizeRollNumber(roll);
        try {
            return !normalized.isEmpty() && Pattern.compile(AppConfig.rollNumberPattern()).matcher(normalized).matches();
        } catch (java.util.regex.PatternSyntaxException e) {
            // A broken pattern in the configuration must not lock everybody out.
            return normalized.length() >= 5 && normalized.length() <= 20;
        }
    }

    /** Digits only, for comparing phone numbers written in different styles. */
    public static String phoneDigits(String phone) {
        if (phone == null) {
            return null;
        }
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() > 10 && digits.startsWith("91")) {
            digits = digits.substring(digits.length() - 10);
        }
        return digits.isEmpty() ? null : digits;
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Trims and converts blank strings to null, for optional fields. */
    public static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
