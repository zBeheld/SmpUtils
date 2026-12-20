package me.Beheld.smpUtils.auction.util;

/** Formats a millisecond duration as a short human string like {@code 1d 4h} or {@code 12m}. */
public final class TimeUtil {

    private TimeUtil() {
    }

    public static String formatDuration(long millis) {
        if (millis <= 0) {
            return "expired";
        }
        long totalSeconds = millis / 1000L;
        long days = totalSeconds / 86_400L;
        long hours = (totalSeconds % 86_400L) / 3_600L;
        long minutes = (totalSeconds % 3_600L) / 60L;
        long seconds = totalSeconds % 60L;

        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append("d ").append(hours).append('h');
        } else if (hours > 0) {
            sb.append(hours).append("h ").append(minutes).append('m');
        } else if (minutes > 0) {
            sb.append(minutes).append("m ").append(seconds).append('s');
        } else {
            sb.append(seconds).append('s');
        }
        return sb.toString();
    }
}
