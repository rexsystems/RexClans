package me.rexsystems.rexClans.model;

import java.util.Locale;

/** How players get into a clan. */
public enum JoinMode {
    /** Only invited players can join. */
    INVITE,
    /** Players can send a request that an officer accepts. Invites still work. */
    REQUEST,
    /** Anyone can join with /clan join. */
    OPEN;

    public static JoinMode parse(String value, JoinMode fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
