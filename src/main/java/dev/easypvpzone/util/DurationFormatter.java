package dev.easypvpzone.util;

/** Compact human-readable duration formatting for messages and placeholders. */
public final class DurationFormatter {
    private DurationFormatter() {}

    public static String formatMillis(long milliseconds) {
        long seconds = Math.max(0, milliseconds / 1_000);
        long days = seconds / 86_400;
        long hours = seconds % 86_400 / 3_600;
        long minutes = seconds % 3_600 / 60;
        long remainingSeconds = seconds % 60;
        StringBuilder value = new StringBuilder();
        if (days > 0) value.append(days).append("d ");
        if (days > 0 || hours > 0) value.append(hours).append("h ");
        if (days > 0 || hours > 0 || minutes > 0) value.append(minutes).append("m ");
        return value.append(remainingSeconds).append("s").toString();
    }
}
