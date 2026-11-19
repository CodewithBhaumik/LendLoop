package com.lendloop.utils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Friendly date and time formatting used across the UI. */
public final class DateUtil {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private DateUtil() {
    }

    public static String date(LocalDate d) {
        return d == null ? "—" : d.format(DATE);
    }

    public static String shortDate(LocalDate d) {
        return d == null ? "—" : d.format(SHORT);
    }

    public static String dayDate(LocalDate d) {
        return d == null ? "—" : d.format(DAY);
    }

    public static String month(LocalDate d) {
        return d.format(MONTH);
    }

    public static String dateTime(LocalDateTime t) {
        return t == null ? "—" : t.format(SHORT) + ", " + t.format(TIME);
    }

    /** "18 - 21 Nov" or "28 Nov - 2 Dec". */
    public static String range(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return "—";
        }
        if (start.equals(end)) {
            return shortDate(start);
        }
        if (start.getMonth() == end.getMonth() && start.getYear() == end.getYear()) {
            return start.getDayOfMonth() + " – " + end.format(SHORT);
        }
        return start.format(SHORT) + " – " + end.format(SHORT);
    }

    /** "just now", "5 min ago", "3 h ago", "Yesterday", "4 days ago", or a date. */
    public static String relative(LocalDateTime t) {
        if (t == null) {
            return "";
        }
        Duration ago = Duration.between(t, LocalDateTime.now());
        if (ago.isNegative() || ago.toMinutes() < 1) {
            return "just now";
        }
        if (ago.toMinutes() < 60) {
            return ago.toMinutes() + " min ago";
        }
        if (ago.toHours() < 24) {
            return ago.toHours() + " h ago";
        }
        long days = ChronoUnit.DAYS.between(t.toLocalDate(), LocalDate.now());
        if (days <= 1) {
            return "Yesterday";
        }
        if (days < 7) {
            return days + " days ago";
        }
        return date(t.toLocalDate());
    }

    /** Text for a due date relative to today. */
    public static String dueText(LocalDate due) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(), due);
        if (days < -1) {
            return "Overdue by " + (-days) + " days";
        }
        if (days == -1) {
            return "Overdue by 1 day";
        }
        if (days == 0) {
            return "Due today";
        }
        if (days == 1) {
            return "Due tomorrow";
        }
        return days + " days left";
    }

    public static String days(long n) {
        return n == 1 ? "1 day" : n + " days";
    }

    public static String greeting() {
        LocalTime now = LocalTime.now();
        if (now.isBefore(LocalTime.NOON)) {
            return "Good morning";
        }
        if (now.isBefore(LocalTime.of(17, 0))) {
            return "Good afternoon";
        }
        return "Good evening";
    }
}
