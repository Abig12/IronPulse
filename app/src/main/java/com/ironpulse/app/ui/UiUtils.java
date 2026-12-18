package com.ironpulse.app.ui;

import android.content.Context;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class UiUtils {
    private UiUtils() {
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static String number(int value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }

    public static String duration(int totalSeconds) {
        int seconds = Math.max(0, totalSeconds);
        int hours = seconds / 3600;
        int minutes = (seconds % 3600) / 60;
        int secs = seconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, secs);
    }

    public static String memberSince(long timestamp) {
        String formatted = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
                .format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()));
        return "MEMBER SINCE " + formatted.toUpperCase(Locale.US);
    }

    public static String fullDate(LocalDate date) {
        return DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US).format(date);
    }

    public static String sessionWhen(long timestamp) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate();
        LocalDate today = LocalDate.now(zone);
        String day;
        if (date.equals(today)) {
            day = "Today";
        } else if (date.equals(today.minusDays(1))) {
            day = "Yesterday";
        } else {
            day = DateTimeFormatter.ofPattern("MMM d", Locale.US).format(date);
        }
        return day + " · " + DateTimeFormatter.ofPattern("HH:mm", Locale.US)
                .format(Instant.ofEpochMilli(timestamp).atZone(zone));
    }
}
