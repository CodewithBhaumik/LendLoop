package com.lendloop.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Settings from the {@code lendloop.*} section of application.yml. */
@ConfigurationProperties("lendloop")
public record AppProperties(College college, Jwt jwt, String uploadsDir, String corsOrigins, String mailFrom,
                            boolean demoMode, Rules rules, long maintenanceIntervalMs) {

    public record College(String name, String shortName, String emailDomains, String rollNumberPattern,
                          String rollNumberHint) {

        /** Allowed registration e-mail domains, e.g. {@code [thapar.edu]}. */
        public List<String> domains() {
            return Arrays.stream(emailDomains.split(","))
                    .map(s -> s.trim().toLowerCase(Locale.ROOT))
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
    }

    public record Jwt(String secret, int expiryHours) {
    }

    public record Rules(int offerExpiryHours, int listingLifetimeDays, int otpMinutes, int maxAdvanceBookingDays,
                        int depositSettlementDays) {
    }
}
