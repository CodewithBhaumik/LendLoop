package com.lendloop.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Date formatting for texts the server writes (notifications, e-mails, error messages). */
public final class Format {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private Format() {
    }

    public static String date(LocalDate d) {
        return d == null ? "-" : d.format(DATE);
    }

    public static String dateTime(LocalDateTime t) {
        return t == null ? "-" : t.format(SHORT) + ", " + t.format(TIME);
    }

    /** "18 - 21 Nov" or "28 Nov - 2 Dec". */
    public static String range(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return "-";
        }
        if (start.equals(end)) {
            return start.format(SHORT);
        }
        if (start.getMonth() == end.getMonth() && start.getYear() == end.getYear()) {
            return start.getDayOfMonth() + " - " + end.format(SHORT);
        }
        return start.format(SHORT) + " - " + end.format(SHORT);
    }

    public static String days(long n) {
        return n == 1 ? "1 day" : n + " days";
    }
}
