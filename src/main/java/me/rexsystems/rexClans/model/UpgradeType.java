package me.rexsystems.rexClans.model;

import java.util.Locale;

/** Clan upgrades bought with bank money. Tier 0 is what every new clan starts with. */
public enum UpgradeType {
    MEMBERS("members"),
    HOMES("homes"),
    CHEST("chest"),
    ALLIES("allies"),
    BANK("bank"),
    XP_BOOST("xp-boost");

    private final String key;

    UpgradeType(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    public static UpgradeType parse(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        for (UpgradeType type : values()) {
            if (type.key.equals(normalized)) {
                return type;
            }
        }
        return null;
    }
}
