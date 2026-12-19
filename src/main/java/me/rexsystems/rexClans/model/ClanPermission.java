package me.rexsystems.rexClans.model;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Things a clan role can be allowed to do. The leader can always do everything,
 * including the leader-only actions that are not in this list (disband, transfer,
 * rename and editing role permissions).
 */
public enum ClanPermission {
    INVITE("Invite players and accept join requests"),
    KICK("Kick lower ranked members"),
    PROMOTE("Promote lower ranked members"),
    DEMOTE("Demote lower ranked members"),
    DEPOSIT("Put money in the clan bank"),
    WITHDRAW("Take money out of the clan bank"),
    CHEST("Open the clan chest"),
    HOME("Teleport to clan homes"),
    SETHOME("Set and delete clan homes"),
    RELATIONS("Manage allies and enemies"),
    WAR("Declare, accept and surrender wars"),
    UPGRADE("Buy clan upgrades with bank money"),
    SETTINGS("Change description, MOTD, tag, join mode and friendly fire");

    private final String description;

    ClanPermission(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ClanPermission parse(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        for (ClanPermission permission : values()) {
            if (permission.name().equals(normalized)) {
                return permission;
            }
        }
        return null;
    }

    public static Set<ClanPermission> all() {
        return EnumSet.allOf(ClanPermission.class);
    }
}
