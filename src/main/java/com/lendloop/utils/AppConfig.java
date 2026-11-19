package com.lendloop.utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Application settings (not database credentials). Defaults come from the bundled
 * {@code /config/app.properties}; a {@code config/app.properties} file next to the
 * project overrides them, e.g. to change the allowed college e-mail domains or the
 * roll-number rule.
 */
public final class AppConfig {

    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = AppConfig.class.getResourceAsStream("/config/app.properties")) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (IOException ignored) {
            // fall back to hard-coded defaults
        }
        Path override = Paths.get("config", "app.properties");
        if (Files.isRegularFile(override)) {
            try (Reader reader = Files.newBufferedReader(override, StandardCharsets.UTF_8)) {
                PROPS.load(reader);
            } catch (IOException ignored) {
                // keep bundled defaults
            }
        }
    }

    private AppConfig() {
    }

    /** Changes a setting at runtime (used by tests and developer tools). */
    public static void set(String key, String value) {
        if (value == null) {
            PROPS.remove(key);
        } else {
            PROPS.setProperty(key, value);
        }
    }

    private static int intValue(String key, int fallback) {
        try {
            return Integer.parseInt(PROPS.getProperty(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String collegeName() {
        return PROPS.getProperty("college.name", "Campus University");
    }

    public static String collegeShortName() {
        return PROPS.getProperty("college.short-name", collegeName());
    }

    /** E-mail domains accepted at registration, e.g. {@code thapar.edu}. */
    public static List<String> allowedEmailDomains() {
        return Arrays.stream(PROPS.getProperty("college.email.domains", "campus.edu").split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    /**
     * Regular expression a roll number must match. The default is deliberately generic
     * (5-20 letters, digits, '-' or '/') because the official format must come from the
     * institute; administrators can tighten it in config/app.properties.
     */
    public static String rollNumberPattern() {
        return PROPS.getProperty("college.roll-number.pattern", "^[A-Za-z0-9/-]{5,20}$");
    }

    /** Help text shown under the roll-number field. */
    public static String rollNumberHint() {
        return PROPS.getProperty("college.roll-number.hint", "As printed on your college ID card");
    }

    /** Folder where uploaded item photos, profile pictures and evidence are stored. */
    public static Path uploadsDirectory() {
        String configured = PROPS.getProperty("uploads.dir", "").trim();
        Path dir = configured.isEmpty()
                ? Paths.get(System.getProperty("user.home"), ".lendloop", "uploads")
                : Paths.get(configured);
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
            // reported when a file is actually saved
        }
        return dir;
    }

    /** How far ahead a booking may start. */
    public static int maxAdvanceBookingDays() {
        return intValue("booking.max-advance-days", 60);
    }

    /** Hours an offer stays open before it expires automatically. */
    public static int offerExpiryHours() {
        return intValue("offers.expiry-hours", 48);
    }

    /** Days a listing stays live before it expires and must be renewed. */
    public static int listingLifetimeDays() {
        return intValue("listings.lifetime-days", 60);
    }

    /** Minutes an e-mail verification code stays valid. */
    public static int otpValidityMinutes() {
        return intValue("verification.otp-minutes", 10);
    }

    /** Show the demo account buttons on the sign-in screen. */
    public static boolean demoQuickLogin() {
        return Boolean.parseBoolean(PROPS.getProperty("demo.quick-login", "true"));
    }

    /** Minutes between background reminder checks. */
    public static int reminderIntervalMinutes() {
        return intValue("reminders.interval-minutes", 5);
    }
}
