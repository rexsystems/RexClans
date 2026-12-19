package me.rexsystems.rexClans.logic;

import java.util.Locale;

/** What clan leaderboards can be sorted by. */
public enum TopMetric {
    SCORE,
    LEVEL,
    KILLS,
    KDR,
    BANK,
    MEMBERS,
    WARS;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static TopMetric parse(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (normalized.equals("WAR_WINS") || normalized.equals("WAR")) {
            return WARS;
        }
        for (TopMetric metric : values()) {
            if (metric.name().equals(normalized)) {
                return metric;
            }
        }
        return null;
    }
}
