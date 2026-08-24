package com.foodexpress.util;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Formatting helpers for the {@link LocalDateTime} values used throughout the demo data.
 */
public final class DateTimeUtil {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    private static final DateTimeFormatter DATE_ONLY =
            DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME_ONLY =
            DateTimeFormatter.ofPattern("hh:mm a");

    private DateTimeUtil() {
    }

    public static String format(LocalDateTime value) {
        return value == null ? "-" : value.format(DATE_TIME);
    }

    public static String formatDate(LocalDateTime value) {
        return value == null ? "-" : value.format(DATE_ONLY);
    }

    public static String formatTime(LocalDateTime value) {
        return value == null ? "-" : value.format(TIME_ONLY);
    }

    /**
     * Renders a human friendly age, e.g. {@code "12 minutes ago"}. Used by notification and
     * order lists.
     */
    public static String relative(LocalDateTime value) {
        if (value == null) {
            return "-";
        }
        Duration age = Duration.between(value, LocalDateTime.now());
        if (age.isNegative()) {
            return "just now";
        }
        long minutes = age.toMinutes();
        if (minutes < 1) {
            return "just now";
        }
        if (minutes < 60) {
            return minutes + (minutes == 1 ? " minute ago" : " minutes ago");
        }
        long hours = age.toHours();
        if (hours < 24) {
            return hours + (hours == 1 ? " hour ago" : " hours ago");
        }
        long days = age.toDays();
        if (days < 30) {
            return days + (days == 1 ? " day ago" : " days ago");
        }
        return formatDate(value);
    }

    /** Renders a duration in minutes as {@code "35 min"} or {@code "1 h 15 min"}. */
    public static String minutesLabel(int minutes) {
        if (minutes < 60) {
            return minutes + " min";
        }
        int hours = minutes / 60;
        int rest = minutes % 60;
        return rest == 0 ? hours + " h" : hours + " h " + rest + " min";
    }
}
