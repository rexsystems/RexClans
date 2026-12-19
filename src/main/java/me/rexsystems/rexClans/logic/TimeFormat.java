package me.rexsystems.rexClans.logic;

public final class TimeFormat {

    private TimeFormat() {
    }

    /** 3725 seconds becomes "1h 2m 5s". Zero parts are left out. */
    public static String seconds(long totalSeconds) {
        long seconds = Math.max(0L, totalSeconds);
        long days = seconds / 86_400L;
        seconds %= 86_400L;
        long hours = seconds / 3_600L;
        seconds %= 3_600L;
        long minutes = seconds / 60L;
        seconds %= 60L;
        StringBuilder builder = new StringBuilder();
        if (days > 0) {
            builder.append(days).append("d ");
        }
        if (hours > 0) {
            builder.append(hours).append("h ");
        }
        if (minutes > 0) {
            builder.append(minutes).append("m ");
        }
        if (seconds > 0 || builder.isEmpty()) {
            builder.append(seconds).append('s');
        }
        return builder.toString().trim();
    }

    /** Countdown style "4:07" or "1:02:03". */
    public static String clock(long totalSeconds) {
        long seconds = Math.max(0L, totalSeconds);
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long rest = seconds % 60L;
        if (hours > 0) {
            return String.format("%d:%02d:%02d", hours, minutes, rest);
        }
        return String.format("%d:%02d", minutes, rest);
    }
}
